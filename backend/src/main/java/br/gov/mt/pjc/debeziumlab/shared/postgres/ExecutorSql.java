package br.gov.mt.pjc.debeziumlab.shared.postgres;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.postgresql.util.PGobject;
import org.postgresql.util.PSQLWarning;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.Statement;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * O ÚNICO ponto do backend que executa SQL. Mede o tempo, captura avisos (NOTICE/INFO) e o SQLSTATE dos
 * erros, devolve as linhas como mapas e registra cada comando como uma {@link ChamadaDto} com o psql
 * equivalente ({@code docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "..."}).
 * Os services só dizem QUAL SQL rodar.
 *
 * <p>Conexões: o pool Agroal (usuário lab_admin, autocommit). Transações explícitas mandam BEGIN/COMMIT/ROLLBACK
 * como comandos visíveis no terminal: é assim que o módulo de outbox mostra o pedido e o evento na MESMA transação.
 */
@ApplicationScoped
public class ExecutorSql {

    /** Linhas mostradas no campo "resposta" do terminal. */
    private static final int LINHAS_NO_TERMINAL = 15;
    private static final int LARGURA_VALOR = 80;

    @Inject
    AgroalDataSource dataSource;

    @Inject
    RegistroChamadas registro;

    @ConfigProperty(name = "lab.postgres.usuario")
    String usuarioAdmin;

    @FunctionalInterface
    public interface Trabalho<T> {
        T executar(SessaoSql sessao) throws SQLException;
    }

    // -------------------------------------------------------------------------------------------------
    // Conexões
    // -------------------------------------------------------------------------------------------------

    /** Empresta uma conexão do pool (lab_admin, autocommit) e devolve ao terminar. */
    public <T> T comConexao(Trabalho<T> trabalho) {
        try (Connection conexao = obter()) {
            return trabalho.executar(sessao(conexao, null, false));
        } catch (SQLException e) {
            throw traduzir(e);
        }
    }

    /** Como {@link #comConexao}, sem registrar no terminal (badge de saúde, espera em laço). */
    public <T> T silencioso(Trabalho<T> trabalho) {
        try (Connection conexao = obter()) {
            return trabalho.executar(sessao(conexao, chamada -> {
            }, false));
        } catch (SQLException e) {
            throw traduzir(e);
        }
    }

    /**
     * Executa o trabalho entre BEGIN e COMMIT, enviados como comandos visíveis no terminal. Qualquer exceção
     * vira ROLLBACK (também visível) e é repassada.
     */
    public <T> T emTransacao(Trabalho<T> trabalho) {
        return comConexao(sessao -> transacao(sessao, trabalho));
    }

    /** BEGIN ... COMMIT numa sessão já aberta (o ROLLBACK acontece se o trabalho falhar). */
    public <T> T transacao(SessaoSql sessao, Trabalho<T> trabalho) throws SQLException {
        sessao.sql("BEGIN");
        try {
            T resultado = trabalho.executar(sessao);
            sessao.sql("COMMIT");
            return resultado;
        } catch (RuntimeException | SQLException e) {
            try {
                sessao.sql("ROLLBACK");
            } catch (RuntimeException ignorada) {
                // a conexão pode ter caído; o erro original é o que importa
            }
            throw e;
        }
    }

    /** Atalho: um comando no pool. */
    public TabelaDto consultar(String sql) {
        return comConexao(sessao -> sessao.sql(sql));
    }

    public SessaoSql sessao(Connection conexao, Consumer<ChamadaDto> coletor, boolean interativa) {
        return new SessaoSql(this, conexao, usuarioAdmin, interativa, coletor);
    }

    public String usuarioAdmin() {
        return usuarioAdmin;
    }

    private Connection obter() {
        try {
            return dataSource.getConnection();
        } catch (SQLException e) {
            throw new BancoIndisponivelException(causaRaiz(e));
        }
    }

    // -------------------------------------------------------------------------------------------------
    // Execução
    // -------------------------------------------------------------------------------------------------

    /** Executa um comando (ou vários separados por ";"), registra a chamada e devolve o último resultado. */
    TabelaDto executar(SessaoSql sessao, String sql, int limiteLinhas) {
        long inicio = System.nanoTime();
        List<String> avisos = new ArrayList<>();
        Connection conexao = sessao.conexao();
        try (Statement comando = conexao.createStatement()) {
            boolean temLinhas = comando.execute(sql);
            TabelaDto tabela = null;
            Long afetadas = null;
            while (true) {
                if (temLinhas) {
                    try (ResultSet linhas = comando.getResultSet()) {
                        tabela = ler(linhas, limiteLinhas);
                    }
                } else {
                    int contagem = comando.getUpdateCount();
                    if (contagem == -1) {
                        break;
                    }
                    afetadas = (afetadas == null ? 0 : afetadas) + contagem;
                }
                temLinhas = comando.getMoreResults();
            }
            coletarAvisos(comando.getWarnings(), avisos);
            coletarAvisos(conexao.getWarnings(), avisos);
            conexao.clearWarnings();
            TabelaDto resultado = tabela != null
                    ? new TabelaDto(tabela.colunas(), tabela.linhas(), afetadas, tabela.truncado(), List.copyOf(avisos))
                    : new TabelaDto(List.of(), List.of(), afetadas == null ? 0L : afetadas, false, List.copyOf(avisos));
            registrar(sessao, sql, avisos, resposta(resultado), null, RegistroChamadas.duracaoMs(inicio));
            return resultado;
        } catch (SQLException e) {
            try {
                coletarAvisos(conexao.getWarnings(), avisos);
                conexao.clearWarnings();
            } catch (SQLException ignorada) {
                // conexão perdida
            }
            if (e.getSQLState() != null) {
                avisos.add("SQLSTATE: " + e.getSQLState());
            }
            registrar(sessao, sql, avisos, null, PostgresException.mensagem(e), RegistroChamadas.duracaoMs(inicio));
            throw traduzir(e);
        }
    }

    private void registrar(SessaoSql sessao, String sql, List<String> avisos, String resposta, String erro, double duracaoMs) {
        String mascarado = MascaraUtils.mascararSql(sql);
        String tabela = SqlUtils.tabelaPrincipal(sql);
        ChamadaDto chamada = new ChamadaDto(ChamadaDto.ALVO_POSTGRES,
                sessao.interativa() ? CliUtils.umaLinha(mascarado) : CliUtils.psql(mascarado),
                "SQL", CliUtils.BANCO + (tabela == null ? "" : "/" + tabela), null, duracaoMs, sessao.usuario(),
                List.copyOf(avisos), MascaraUtils.truncar(mascarado), MascaraUtils.truncar(resposta), erro);
        if (sessao.coletor() != null) {
            sessao.coletor().accept(chamada);
        } else if (RegistroChamadas.ativo()) {
            registro.registrar(chamada);
        }
    }

    private static void coletarAvisos(SQLWarning aviso, List<String> avisos) {
        for (SQLWarning atual = aviso; atual != null; atual = atual.getNextWarning()) {
            String severidade = "AVISO";
            if (atual instanceof PSQLWarning psql && psql.getServerErrorMessage() != null) {
                severidade = psql.getServerErrorMessage().getSeverity();
            }
            avisos.add(severidade + ": " + atual.getMessage());
        }
    }

    public static RuntimeException traduzir(SQLException e) {
        String estado = e.getSQLState();
        if (estado != null && estado.startsWith("08")) {
            return new BancoIndisponivelException(e);
        }
        return new PostgresException(e);
    }

    private static Throwable causaRaiz(Throwable e) {
        Throwable atual = e;
        while (atual.getCause() != null && atual.getCause() != atual) {
            atual = atual.getCause();
        }
        return atual;
    }

    // -------------------------------------------------------------------------------------------------
    // Conversão das linhas
    // -------------------------------------------------------------------------------------------------

    private static TabelaDto ler(ResultSet linhas, int limite) throws SQLException {
        ResultSetMetaData meta = linhas.getMetaData();
        int total = meta.getColumnCount();
        List<String> colunas = new ArrayList<>(total);
        for (int i = 1; i <= total; i++) {
            String nome = meta.getColumnLabel(i);
            // nomes repetidos (ex.: "?column?") ganham sufixo para não se sobrescreverem no mapa
            String unico = nome;
            for (int n = 2; colunas.contains(unico); n++) {
                unico = nome + "_" + n;
            }
            colunas.add(unico);
        }
        List<Map<String, Object>> resultado = new ArrayList<>();
        boolean truncado = false;
        while (linhas.next()) {
            if (resultado.size() >= limite) {
                truncado = true;
                break;
            }
            Map<String, Object> linha = new LinkedHashMap<>();
            for (int i = 1; i <= total; i++) {
                linha.put(colunas.get(i - 1), valor(linhas, i, meta.getColumnType(i)));
            }
            resultado.add(linha);
        }
        return new TabelaDto(colunas, resultado, null, truncado, List.of());
    }

    private static Object valor(ResultSet linhas, int coluna, int tipo) throws SQLException {
        if (tipo == Types.TIMESTAMP_WITH_TIMEZONE || "timestamptz".equals(linhas.getMetaData().getColumnTypeName(coluna))) {
            OffsetDateTime data = linhas.getObject(coluna, OffsetDateTime.class);
            return data == null ? null : data.atZoneSameInstant(java.time.ZoneId.systemDefault()).toOffsetDateTime().toString();
        }
        if (tipo == Types.NUMERIC) {
            BigDecimal numero = linhas.getBigDecimal(coluna);
            // numeric vira texto ("41.90"): o mesmo formato que o Debezium entrega com decimal.handling.mode=string
            return numero == null ? null : numero.toPlainString();
        }
        return converter(linhas.getObject(coluna));
    }

    private static Object converter(Object valor) throws SQLException {
        if (valor == null) {
            return null;
        }
        if (valor instanceof PGobject objeto) {
            return objeto.getValue();
        }
        if (valor instanceof Array lista) {
            Object[] itens = (Object[]) lista.getArray();
            List<Object> convertidos = new ArrayList<>(itens.length);
            for (Object item : itens) {
                convertidos.add(converter(item));
            }
            return convertidos;
        }
        if (valor instanceof byte[] bytes) {
            return "\\x" + HexFormat.of().formatHex(bytes);
        }
        if (valor instanceof Number || valor instanceof Boolean || valor instanceof String) {
            return valor;
        }
        if (valor instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime().toString();
        }
        if (valor instanceof java.sql.Date data) {
            return data.toLocalDate().toString();
        }
        return valor.toString();
    }

    /** Texto do campo "resposta": as primeiras linhas no formato "a | b", ou "N linhas afetadas". */
    static String resposta(TabelaDto tabela) {
        if (tabela.colunas().isEmpty()) {
            long n = tabela.linhasAfetadas() == null ? 0 : tabela.linhasAfetadas();
            return n == 0 ? "OK" : n + (n == 1 ? " linha afetada" : " linhas afetadas");
        }
        StringBuilder texto = new StringBuilder();
        int quantidade = tabela.linhas().size();
        texto.append(quantidade).append(tabela.truncado() ? "+" : "").append(quantidade == 1 ? " linha" : " linhas").append('\n');
        texto.append(String.join(" | ", tabela.colunas()));
        int mostradas = 0;
        for (Map<String, Object> linha : tabela.linhas()) {
            if (mostradas++ >= LINHAS_NO_TERMINAL) {
                texto.append("\n… (+").append(quantidade - LINHAS_NO_TERMINAL).append(" linhas)");
                break;
            }
            texto.append('\n');
            List<String> valores = new ArrayList<>();
            for (String coluna : tabela.colunas()) {
                valores.add(curto(linha.get(coluna)));
            }
            texto.append(String.join(" | ", valores));
        }
        return texto.toString();
    }

    private static String curto(Object valor) {
        if (valor == null) {
            return "NULL";
        }
        String texto = valor.toString().replace('\n', ' ');
        return texto.length() > LARGURA_VALOR ? texto.substring(0, LARGURA_VALOR) + "…" : texto;
    }
}
