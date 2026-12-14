package br.gov.mt.pjc.debeziumlab.features.eventos.services;

import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ClienteDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ClienteRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.IdentidadeDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.LoteDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.LoteRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoAlteracaoDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.enums.ModoIdentidadeEnum;
import br.gov.mt.pjc.debeziumlab.features.eventos.enums.OperacaoLoteEnum;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.postgres.SessaoSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils.literal;

/**
 * DML nas tabelas do domínio com JDBC puro: cada INSERT/UPDATE/DELETE é uma transação (autocommit) que vai para o
 * WAL; o conector lab-loja lê o WAL e o evento chega pelo SSE. Também troca a REPLICA IDENTITY e gera lotes.
 */
@ApplicationScoped
public class DominioService {

    private static final String CLIENTE = "id, nome, email, cidade, criado_em";
    private static final String PRODUTO = "id, sku, nome, preco, estoque";
    private static final String[] CIDADES = {"Cuiabá", "Várzea Grande", "Rondonópolis", "Sinop", "Tangará da Serra", "Cáceres"};

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    public List<ClienteDto> clientes() {
        return sql.consultar("SELECT " + CLIENTE + " FROM loja.clientes ORDER BY id DESC LIMIT 20").linhas().stream().map(ClienteDto::de).toList();
    }

    public ClienteDto inserirCliente(ClienteRequestDto c) {
        return ClienteDto.de(sql.consultar("INSERT INTO loja.clientes (nome, email, cidade) VALUES (" + literal(c.nome()) + ", "
                + literal(c.email()) + ", " + literal(c.cidade()) + ") RETURNING " + CLIENTE).primeira());
    }

    public ClienteDto alterarCliente(int id, ClienteRequestDto c) {
        return ClienteDto.de(unica(sql.consultar("UPDATE loja.clientes SET nome = " + literal(c.nome()) + ", email = " + literal(c.email())
                + ", cidade = " + literal(c.cidade()) + " WHERE id = " + id + " RETURNING " + CLIENTE), "cliente", id));
    }

    public RemocaoDto removerCliente(int id) {
        TabelaDto resultado = sql.consultar("DELETE FROM loja.clientes WHERE id = " + id);
        return new RemocaoDto("cliente " + id, resultado.linhasAfetadas() != null && resultado.linhasAfetadas() > 0);
    }

    public List<ProdutoDto> produtos() {
        return sql.consultar("SELECT " + PRODUTO + " FROM loja.produtos ORDER BY id LIMIT 60").linhas().stream().map(ProdutoDto::de).toList();
    }

    public ProdutoDto inserirProduto(ProdutoRequestDto p) {
        return ProdutoDto.de(sql.consultar("INSERT INTO loja.produtos (sku, nome, preco, estoque) VALUES (" + literal(p.sku()) + ", "
                + literal(p.nome()) + ", " + p.preco() + ", " + p.estoque() + ") RETURNING " + PRODUTO).primeira());
    }

    public ProdutoDto alterarProduto(int id, ProdutoAlteracaoDto p) {
        return ProdutoDto.de(unica(sql.consultar("UPDATE loja.produtos SET nome = " + literal(p.nome()) + ", preco = " + p.preco()
                + ", estoque = " + p.estoque() + " WHERE id = " + id + " RETURNING " + PRODUTO), "produto", id));
    }

    public RemocaoDto removerProduto(int id) {
        TabelaDto resultado = sql.consultar("DELETE FROM loja.produtos WHERE id = " + id);
        return new RemocaoDto("produto " + id, resultado.linhasAfetadas() != null && resultado.linhasAfetadas() > 0);
    }

    public List<IdentidadeDto> identidades() {
        return sql.comConexao(this::identidades);
    }

    public IdentidadeDto alterarIdentidade(String tabela, ModoIdentidadeEnum modo) {
        return sql.comConexao(sessao -> {
            sessao.sql("ALTER TABLE loja." + tabela + " REPLICA IDENTITY " + modo.name());
            return identidades(sessao).stream().filter(i -> i.tabela().equals(tabela)).findFirst().orElseThrow();
        });
    }

    /** Uma transação por mudança: cada uma vira um evento com o seu próprio LSN. */
    public LoteDto lote(LoteRequestDto pedido) {
        OperacaoLoteEnum operacao = pedido.operacao();
        return sql.comConexao(sessao -> {
            ConsultasPostgres.Lsn inicial = consultas.lsnAtual(sessao);
            List<Integer> ids = new ArrayList<>();
            if (operacao == OperacaoLoteEnum.ALTERAR_PRODUTOS) {
                List<Integer> sorteados = sessao.sql("SELECT id FROM loja.produtos ORDER BY random() LIMIT " + pedido.quantidade()).linhas().stream()
                        .map(l -> ((Number) l.get("id")).intValue()).toList();
                for (int i = 0; i < pedido.quantidade() && !sorteados.isEmpty(); i++) {
                    int id = sorteados.get(i % sorteados.size());
                    sessao.sql("UPDATE loja.produtos SET estoque = estoque + 1 WHERE id = " + id);
                    ids.add(id);
                }
            } else {
                for (int i = 0; i < pedido.quantidade(); i++) {
                    String sufixo = UUID.randomUUID().toString().substring(0, 8);
                    Map<String, Object> linha = sessao.sql("INSERT INTO loja.clientes (nome, email, cidade) VALUES ("
                            + literal("Cliente lote " + sufixo) + ", " + literal("lote-" + sufixo + "@exemplo.com.br") + ", "
                            + literal(CIDADES[i % CIDADES.length]) + ") RETURNING id").primeira();
                    ids.add(((Number) linha.get("id")).intValue());
                }
            }
            ConsultasPostgres.Lsn fim = consultas.lsnAtual(sessao);
            return new LoteDto(operacao.name(), ids.size(), operacao.getTabela(), operacao.getTopico(), ids, inicial.texto(), inicial.numero(),
                    fim.texto(), fim.numero());
        });
    }

    private List<IdentidadeDto> identidades(SessaoSql sessao) {
        return sessao.sql("""
                SELECT c.relname AS tabela,
                       CASE c.relreplident WHEN 'd' THEN 'DEFAULT' WHEN 'f' THEN 'FULL' WHEN 'n' THEN 'NOTHING' ELSE 'INDEX' END AS modo
                FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = 'loja' AND c.relname IN ('clientes', 'produtos', 'pedidos', 'itens_pedido')
                ORDER BY array_position(ARRAY['clientes', 'produtos', 'pedidos', 'itens_pedido'], c.relname::text)""")
                .linhas().stream().map(l -> new IdentidadeDto((String) l.get("tabela"), (String) l.get("modo"))).toList();
    }

    private static Map<String, Object> unica(TabelaDto tabela, String tipo, int id) {
        if (tabela.linhas().isEmpty()) {
            throw new NaoEncontradoException("O " + tipo + " " + id + " não existe em " + Lab.SCHEMA + ".");
        }
        return tabela.primeira();
    }
}
