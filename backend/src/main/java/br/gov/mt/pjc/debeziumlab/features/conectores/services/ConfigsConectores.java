package br.gov.mt.pjc.debeziumlab.features.conectores.services;

import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A config de cada conector do lab, como vai no {@code PUT /connectors/<nome>/config}. É só JSON: versionável e
 * reaplicável (o opentofu-lab faz o mesmo como código). Também guarda a explicação didática de cada campo.
 */
@ApplicationScoped
public class ConfigsConectores {

    public static final String CLASSE_POSTGRES = "io.debezium.connector.postgresql.PostgresConnector";
    public static final String JSON_CONVERTER = "org.apache.kafka.connect.json.JsonConverter";
    public static final String STRING_CONVERTER = "org.apache.kafka.connect.storage.StringConverter";
    public static final String CAMPO_MASCARA = "column.mask.with.12.chars";
    public static final String CAMPO_SCHEMAS = "value.converter.schemas.enable";

    /** Explicação de cada campo da config (aparece na tela do módulo 3). */
    public static final Map<String, String> EXPLICACOES = Map.ofEntries(
            Map.entry("connector.class", "Classe do conector: o Debezium para PostgreSQL (há um por banco: MySQL, Oracle, SQL Server...)"),
            Map.entry("tasks.max", "O conector Postgres usa sempre 1 tarefa: um slot só pode ter um leitor"),
            Map.entry("database.hostname", "Endereço do Postgres visto pelo Connect (rede do compose)"),
            Map.entry("database.port", "Porta do Postgres dentro da rede do compose"),
            Map.entry("database.user", "lab_cdc: só REPLICATION + SELECT nas tabelas do lab (não é dono nem superusuário)"),
            Map.entry("database.password", "A API do Connect devolve a senha EM CLARO: aqui ela aparece mascarada. Em produção, use um "
                    + "ConfigProvider (${file:...}, ${vault:...} com o OpenBao) e proteja a API do Connect"),
            Map.entry("database.dbname", "Banco de onde vêm as mudanças (um slot lógico pertence a um banco)"),
            Map.entry("topic.prefix", "Prefixo dos tópicos e nome lógico do servidor: loja.clientes vira <prefixo>.loja.clientes"),
            Map.entry("plugin.name", "Plugin de decodificação lógica: pgoutput, embutido no Postgres 10+ (o test_decoding do módulo 2 é só didático)"),
            Map.entry("slot.name", "Slot de replicação PRÓPRIO deste conector: guarda o LSN confirmado no Postgres"),
            Map.entry("publication.name", "Publication que diz quais tabelas o pgoutput envia"),
            Map.entry("publication.autocreate.mode", "disabled: a publication foi criada pelo lab_admin no Preparar (com filtered/all_tables o "
                    + "conector tentaria criá-la e o lab_cdc precisaria ser dono das tabelas)"),
            Map.entry("table.include.list", "Tabelas capturadas (schema.tabela, separadas por vírgula)"),
            Map.entry("signal.data.collection", "Tabela de sinais: um INSERT com type=execute-snapshot dispara um snapshot incremental"),
            Map.entry("decimal.handling.mode", "string: numeric vira \"39.90\"; o padrão precise gera bytes em base64 difíceis de ler"),
            Map.entry("snapshot.mode", "initial: foto das tabelas (op=r) na primeira subida, depois streaming; no_data: só streaming"),
            Map.entry("heartbeat.interval.ms", "Emite um heartbeat a cada 10 s: o offset e o slot avançam mesmo sem mudanças nas tabelas do lab"),
            Map.entry("tombstones.on.delete", "Depois de cada delete, um registro com valor nulo (tombstone) para a compactação apagar a chave"),
            Map.entry("slot.drop.on.stop", "false: parar o conector não apaga o slot (a posição é preservada)"),
            Map.entry("key.converter", "Serialização da chave da mensagem"),
            Map.entry("value.converter", "Serialização do valor: JsonConverter gera JSON"),
            Map.entry(CAMPO_SCHEMAS, "true: cada mensagem carrega o schema junto (envelope {schema, payload}); false: só o payload"),
            Map.entry("key.converter.schemas.enable", "Schema junto da chave (false: só o valor da chave)"),
            Map.entry("transforms", "SMTs aplicadas em ordem a cada registro, antes de gravar no tópico"),
            Map.entry(CAMPO_MASCARA, "Mascara a coluna com 12 asteriscos ANTES de sair do conector: o dado pessoal nem chega ao Kafka"));

    @ConfigProperty(name = "lab.cdc.host")
    String host;

    @ConfigProperty(name = "lab.cdc.porta")
    int porta;

    @ConfigProperty(name = "lab.cdc.usuario")
    String usuario;

    @ConfigProperty(name = "lab.cdc.senha")
    String senha;

    @ConfigProperty(name = "lab.heartbeat-ms")
    int heartbeatMs;

    /** Config desejada de um conector do lab ({@code null} se o nome não for de um conector do lab). */
    public Map<String, String> config(String nome, boolean mascararEmail, boolean schemasJson) {
        return switch (nome) {
            case Lab.CONECTOR_LOJA -> loja();
            case Lab.CONECTOR_OUTBOX -> outbox();
            case Lab.CONECTOR_TRANSFORMADO -> transformado(mascararEmail, schemasJson);
            default -> null;
        };
    }

    /** Conector principal: as quatro tabelas do domínio, com sinais e heartbeat. */
    public Map<String, String> loja() {
        Map<String, String> config = base("lab", Lab.SLOT_LOJA, Lab.PUB_LOJA);
        config.put("table.include.list", String.join(",", Lab.TABELAS_LOJA));
        config.put("signal.data.collection", Lab.SINAIS);
        config.put("snapshot.mode", "initial");
        config.put("heartbeat.interval.ms", String.valueOf(heartbeatMs));
        config.put("tombstones.on.delete", "true");
        return config;
    }

    /**
     * Outbox: só a tabela loja.outbox, sem snapshot (eventos antigos não são republicados) e com o EventRouter, que
     * troca o envelope pelo payload e roteia pelo aggregatetype: aggregatetype=pedido → tópico lab.outbox.pedido.
     */
    public Map<String, String> outbox() {
        Map<String, String> config = base("lab-outbox", Lab.SLOT_OUTBOX, Lab.PUB_OUTBOX);
        config.put("table.include.list", Lab.OUTBOX);
        config.put("snapshot.mode", "no_data");
        config.put("tombstones.on.delete", "false");
        config.put("key.converter", STRING_CONVERTER);
        config.put("value.converter", JSON_CONVERTER);
        config.put(CAMPO_SCHEMAS, "false");
        config.put("transforms", "outbox");
        config.put("transforms.outbox.type", "io.debezium.transforms.outbox.EventRouter");
        config.put("transforms.outbox.route.by.field", "aggregatetype");
        config.put("transforms.outbox.route.topic.replacement", "lab.outbox.${routedByValue}");
        config.put("transforms.outbox.table.field.event.key", "aggregateid");
        config.put("transforms.outbox.table.expand.json.payload", "true");
        config.put("transforms.outbox.table.fields.additional.placement", "type:header:tipoEvento");
        return config;
    }

    /**
     * Conector de demonstração das SMTs (módulo 6): clientes achatados pelo ExtractNewRecordState, sem tombstones,
     * com tópico renomeado e, opcionalmente, o e-mail mascarado e o JSON sem schema.
     */
    public Map<String, String> transformado(boolean mascararEmail, boolean schemasJson) {
        Map<String, String> config = base("lab-transformado", Lab.SLOT_TRANSFORMADO, Lab.PUB_TRANSFORMADO);
        config.put("table.include.list", Lab.CLIENTES);
        config.put("snapshot.mode", "no_data");
        config.put("key.converter", JSON_CONVERTER);
        config.put("key.converter.schemas.enable", "false");
        config.put("value.converter", JSON_CONVERTER);
        config.put(CAMPO_SCHEMAS, String.valueOf(schemasJson));
        if (mascararEmail) {
            config.put(CAMPO_MASCARA, Lab.CLIENTES + ".email");
        }
        config.put("transforms", "unwrap,semTombstone,rota");
        config.put("transforms.unwrap.type", "io.debezium.transforms.ExtractNewRecordState");
        config.put("transforms.unwrap.add.fields", "op,source.ts_ms");
        config.put("transforms.unwrap.delete.tombstone.handling.mode", "rewrite");
        config.put("transforms.semTombstone.type", "org.apache.kafka.connect.transforms.Filter");
        config.put("transforms.semTombstone.predicate", "ehTombstone");
        config.put("predicates", "ehTombstone");
        config.put("predicates.ehTombstone.type", "org.apache.kafka.connect.transforms.predicates.RecordIsTombstone");
        config.put("transforms.rota.type", "org.apache.kafka.connect.transforms.RegexRouter");
        config.put("transforms.rota.regex", "lab-transformado\\.loja\\.(.*)");
        config.put("transforms.rota.replacement", "lab-transformado.$1");
        return config;
    }

    private Map<String, String> base(String prefixo, String slot, String publication) {
        Map<String, String> config = new LinkedHashMap<>();
        config.put("connector.class", CLASSE_POSTGRES);
        config.put("tasks.max", "1");
        config.put("database.hostname", host);
        config.put("database.port", String.valueOf(porta));
        config.put("database.user", usuario);
        config.put("database.password", senha);
        config.put("database.dbname", Lab.BANCO);
        config.put("topic.prefix", prefixo);
        config.put("plugin.name", "pgoutput");
        config.put("slot.name", slot);
        config.put("slot.drop.on.stop", "false");
        config.put("publication.name", publication);
        config.put("publication.autocreate.mode", "disabled");
        config.put("decimal.handling.mode", "string");
        return config;
    }
}
