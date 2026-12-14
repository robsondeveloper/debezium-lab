package br.gov.mt.pjc.debeziumlab.features.schema.services;

import br.gov.mt.pjc.debeziumlab.features.schema.dtos.BuscaDdlDto;
import br.gov.mt.pjc.debeziumlab.features.schema.dtos.ColunaDto;
import br.gov.mt.pjc.debeziumlab.features.schema.dtos.EstadoSchemaDto;
import br.gov.mt.pjc.debeziumlab.features.schema.enums.AcaoSchemaEnum;
import br.gov.mt.pjc.debeziumlab.shared.cdc.ConsumidorCdc;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.postgres.SessaoSql;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils.literal;

/**
 * Módulo 8: o fluxo lógico do Postgres não carrega DDL. Depois de um ALTER TABLE, o próximo evento já vem com o
 * schema novo (o pgoutput manda a mensagem Relation antes da primeira mudança), mas nenhum evento de DDL é emitido.
 */
@ApplicationScoped
public class SchemaService {

    public static final String EXPLICACAO_DDL = "O fluxo lógico do Postgres (pgoutput) não carrega DDL: um ALTER TABLE não vira evento. "
            + "O Debezium só descobre a coluna nova quando chega a próxima mudança na tabela (a mensagem Relation do pgoutput traz "
            + "as colunas atuais). Diferente do MySQL, não existe tópico de histórico de schema; para versionar contratos, use um "
            + "registro de schemas (Avro/JSON Schema) e evolua de forma compatível.";

    @Inject
    ExecutorSql sql;

    @Inject
    ConsumidorCdc consumidor;

    @Inject
    LeitorTopicos leitor;

    public EstadoSchemaDto estado() {
        List<ColunaDto> colunas = sql.comConexao(SchemaService::colunas);
        EventoCdcDto ultimo = consumidor.ultimo(Lab.TOPICO_CLIENTES, e -> EventoCdcDto.ENVELOPE.equals(e.formato()) && e.after() != null);
        List<String> campos = ultimo == null ? List.of() : new ArrayList<>(ultimo.after().keySet());
        return new EstadoSchemaDto(colunas, colunas.stream().anyMatch(c -> "telefone".equals(c.nome())), ultimo, campos);
    }

    public EstadoSchemaDto alterar(AcaoSchemaEnum acao) {
        sql.comConexao(sessao -> {
            boolean tem = colunas(sessao).stream().anyMatch(c -> "telefone".equals(c.nome()));
            if (acao == AcaoSchemaEnum.ADICIONAR_TELEFONE && tem) {
                throw new IllegalStateException("A coluna telefone já existe em loja.clientes.");
            }
            if (acao != AcaoSchemaEnum.ADICIONAR_TELEFONE && !tem) {
                throw new IllegalStateException("A coluna telefone não existe em loja.clientes: adicione primeiro.");
            }
            sessao.sql(acao.getSql());
            return null;
        });
        return estado();
    }

    /** INSERT de um cliente de exemplo (com telefone quando a coluna existe). */
    public Map<String, Object> inserirCliente() {
        return sql.comConexao(sessao -> {
            boolean tem = colunas(sessao).stream().anyMatch(c -> "telefone".equals(c.nome()));
            String sufixo = UUID.randomUUID().toString().substring(0, 6);
            String colunas = "nome, email, cidade" + (tem ? ", telefone" : "");
            String valores = literal("Cliente schema " + sufixo) + ", " + literal("schema-" + sufixo + "@exemplo.com.br") + ", 'Cuiabá'"
                    + (tem ? ", '(65) 99999-" + (1000 + (int) (Math.random() * 9000)) + "'" : "");
            return new LinkedHashMap<>(sessao.sql("INSERT INTO loja.clientes (" + colunas + ") VALUES (" + valores + ") RETURNING *").primeira());
        });
    }

    /** Lê os tópicos lab.loja.* procurando um evento de DDL (não há: é o ponto do exercício). */
    public BuscaDdlDto buscarDdl() {
        List<String> topicos = leitor.topicosCdc().stream().filter(t -> t.startsWith("lab.loja.")).toList();
        int lidos = 0;
        int ddl = 0;
        for (String topico : topicos) {
            for (ConsumerRecord<String, String> registro : leitor.lerTudo(topico)) {
                lidos++;
                if (registro.value() != null && (registro.value().contains("\"ddl\"") || registro.value().contains("\"tableChanges\""))) {
                    ddl++;
                }
            }
        }
        return new BuscaDdlDto(topicos, lidos, ddl, EXPLICACAO_DDL);
    }

    private static List<ColunaDto> colunas(SessaoSql sessao) {
        return sessao.sql("""
                SELECT a.attname AS nome, format_type(a.atttypid, a.atttypmod) AS tipo, NOT a.attnotnull AS nulo
                FROM pg_attribute a
                WHERE a.attrelid = 'loja.clientes'::regclass AND a.attnum > 0 AND NOT a.attisdropped
                ORDER BY a.attnum""").linhas().stream()
                .map(l -> new ColunaDto((String) l.get("nome"), (String) l.get("tipo"), Boolean.TRUE.equals(l.get("nulo")))).toList();
    }
}
