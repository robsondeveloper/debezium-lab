package br.gov.mt.pjc.debeziumlab.features.sistema.services;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConectoresService;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.ComponenteDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.CredenciaisDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.EnderecoDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PluginDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PublicationDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.SaudeDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.StatusDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.TopicoCdcDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.UsuarioDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.enums.EstadoServidorEnum;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.debeziumlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.debeziumlab.shared.http.ServerClient;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import br.gov.mt.pjc.debeziumlab.shared.valkey.ValkeyInstrumentado;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Saúde (badge), status do pipeline (tela Início) e credenciais. */
@ApplicationScoped
public class SistemaService {

    public static final String ATIVO = "ATIVO";
    public static final String INDISPONIVEL = "INDISPONIVEL";

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    @Inject
    ConnectClient connect;

    @Inject
    ServerClient server;

    @Inject
    ValkeyInstrumentado valkey;

    @Inject
    LeitorTopicos leitor;

    /** Nunca falha e não registra chamadas: o frontend consulta a cada 15 s. */
    public SaudeDto saude() {
        long inicio = System.nanoTime();
        try {
            sql.silencioso(sessao -> sessao.sql("SELECT 1"));
        } catch (RuntimeException e) {
            return new SaudeDto(EstadoServidorEnum.INDISPONIVEL.name(), null, RegistroChamadas.duracaoMs(inicio),
                    "O Postgres não respondeu: docker compose ps; docker compose start postgres");
        }
        List<String> problemas = new ArrayList<>();
        List<String> partes = new ArrayList<>();
        partes.add("Postgres");
        String versao = null;
        JsonNode conectores = connect.silencioso("/connectors?expand=status");
        if (conectores == null) {
            problemas.add("Kafka Connect fora do ar");
        } else {
            long rodando = 0;
            for (String nome : JsonUtils.paraMapa(conectores).keySet()) {
                String estado = JsonUtils.texto(conectores.path(nome).path("status").path("connector"), "state");
                if ("RUNNING".equals(estado)) {
                    rodando++;
                }
            }
            for (String nome : List.of(Lab.CONECTOR_LOJA, Lab.CONECTOR_OUTBOX)) {
                String estado = JsonUtils.texto(conectores.path(nome).path("status").path("connector"), "state");
                if (!"RUNNING".equals(estado)) {
                    problemas.add(nome + (estado == null ? " não registrado" : " " + estado));
                }
            }
            partes.add("Connect (" + rodando + (rodando == 1 ? " conector RUNNING)" : " conectores RUNNING)"));
            JsonNode plugins = connect.silencioso("/connector-plugins");
            versao = versaoDebezium(plugins);
        }
        String estadoServidor = estadoServer(server.saude(true));
        if (ATIVO.equals(estadoServidor)) {
            partes.add("Debezium Server UP");
        } else {
            problemas.add("Debezium Server " + ("DOWN".equals(estadoServidor) ? "DOWN" : "fora do ar"));
        }
        try {
            valkey.silencioso("PING");
            partes.add("Valkey no ar");
        } catch (RuntimeException e) {
            problemas.add("Valkey fora do ar");
        }
        String estado = problemas.isEmpty() ? EstadoServidorEnum.ATIVO.name() : EstadoServidorEnum.DEGRADADO.name();
        String detalhe = problemas.isEmpty() ? juntar(partes) : "No ar: " + juntar(partes) + ". Problemas: " + String.join("; ", problemas);
        return new SaudeDto(estado, versao == null ? null : "Debezium " + versao, RegistroChamadas.duracaoMs(inicio), detalhe);
    }

    public StatusDto status() {
        List<ComponenteDto> componentes = new ArrayList<>();
        // Postgres (obrigatório: sem ele a tela não tem o que mostrar → 503)
        Map<String, Object> pg = new LinkedHashMap<>();
        List<SlotDto> slots = new ArrayList<>();
        List<PublicationDto> publications = new ArrayList<>();
        sql.comConexao(sessao -> {
            pg.put("versao", sessao.sql("SHOW server_version").texto());
            pg.put("wal", sessao.sql("SHOW wal_level").texto());
            pg.put("lsn", consultas.lsnAtual(sessao).texto());
            slots.addAll(consultas.slots(sessao));
            TabelaDto pubs = sessao.sql("""
                    SELECT p.pubname, COALESCE(string_agg(t.schemaname || '.' || t.tablename, ',' ORDER BY t.schemaname, t.tablename), '') AS tabelas
                    FROM pg_publication p LEFT JOIN pg_publication_tables t ON t.pubname = p.pubname
                    GROUP BY p.pubname ORDER BY p.pubname""");
            for (Map<String, Object> linha : pubs.linhas()) {
                String tabelas = (String) linha.get("tabelas");
                publications.add(new PublicationDto((String) linha.get("pubname"), tabelas.isEmpty() ? List.of() : List.of(tabelas.split(","))));
            }
            return null;
        });
        String versaoPostgres = String.valueOf(pg.get("versao")).split(" ")[0];
        componentes.add(new ComponenteDto("Postgres", ATIVO, Lab.BANCO + " · wal_level=" + pg.get("wal") + " · " + slots.size() + " slots"));

        String versaoConnect = null;
        String versaoDebezium = null;
        List<PluginDto> plugins = new ArrayList<>();
        List<ConectorResumoDto> conectores = new ArrayList<>();
        try {
            versaoConnect = JsonUtils.texto(connect.get("/"), "version");
            JsonNode listaPlugins = connect.get("/connector-plugins");
            for (JsonNode plugin : listaPlugins.values()) {
                plugins.add(new PluginDto(JsonUtils.texto(plugin, "class"), JsonUtils.texto(plugin, "type"), JsonUtils.texto(plugin, "version")));
            }
            versaoDebezium = versaoDebezium(listaPlugins);
            conectores.addAll(ConectoresService.resumos(connect.get("/connectors?expand=status&expand=info")));
            componentes.add(new ComponenteDto("Kafka Connect", ATIVO, "worker " + versaoConnect + ", " + conectores.size()
                    + (conectores.size() == 1 ? " conector" : " conectores")));
        } catch (DependenciaIndisponivelException e) {
            componentes.add(new ComponenteDto("Kafka Connect", INDISPONIVEL, "Não respondeu: docker compose start connect"));
        }

        RespostaHttp saudeServer = server.saude(false);
        String estadoServer = estadoServer(saudeServer);
        componentes.add(new ComponenteDto("Debezium Server", ATIVO.equals(estadoServer) ? ATIVO : INDISPONIVEL,
                saudeServer == null ? "Não respondeu (só é alcançável na rede do compose)" : "health " + JsonUtils.texto(saudeServer.getJson(), "status")));

        try {
            Object chaves = valkey.executar("SCAN 0 MATCH " + Lab.PREFIXO_STREAM + "* TYPE stream COUNT 1000");
            int quantidade = chaves instanceof List<?> lista && lista.size() == 2 && lista.get(1) instanceof List<?> itens ? itens.size() : 0;
            componentes.add(new ComponenteDto("Valkey", ATIVO, quantidade + (quantidade == 1 ? " stream" : " streams") + " do Debezium Server"));
        } catch (RuntimeException e) {
            componentes.add(new ComponenteDto("Valkey", INDISPONIVEL, "Não respondeu: docker compose start valkey"));
        }

        List<TopicoCdcDto> topicos = new ArrayList<>();
        try {
            leitor.mensagens(leitor.topicosCdc()).forEach((nome, total) -> topicos.add(new TopicoCdcDto(nome, total, Lab.origemTopico(nome))));
        } catch (RuntimeException e) {
            // Kafka fora: a lista fica vazia; a chamada com erro aparece no terminal
        }
        return new StatusDto(versaoDebezium, versaoConnect, versaoPostgres, (String) pg.get("wal"), (String) pg.get("lsn"), componentes, plugins,
                conectores, slots, publications, topicos);
    }

    public CredenciaisDto credenciais() {
        return new CredenciaisDto(
                List.of(new EnderecoDto("Frontend do lab", Lab.FRONTEND_HOST),
                        new EnderecoDto("API do backend (Swagger)", Lab.BACKEND_HOST + "/q/swagger-ui"),
                        new EnderecoDto("API REST do Kafka Connect", Lab.CONNECT_HOST),
                        new EnderecoDto("Postgres (banco loja)", "postgresql://" + Lab.POSTGRES_HOST + "/" + Lab.BANCO),
                        new EnderecoDto("Kafka (listener externo)", Lab.KAFKA_HOST),
                        new EnderecoDto("Valkey", "redis://" + Lab.VALKEY_HOST)),
                List.of(new UsuarioDto("lab_admin", "lab_admin_senha", "superusuário do banco loja (backend, console, publications)"),
                        new UsuarioDto(Lab.USUARIO_CDC, "lab_cdc_senha", "REPLICATION + SELECT nas tabelas (conectores e Debezium Server)")),
                List.of("docker exec -it " + Lab.CONTAINER_POSTGRES + " psql -U lab_admin -d loja",
                        "curl -s '" + Lab.CONNECT_HOST + "/connectors?expand=status' | jq",
                        "docker exec -it " + Lab.CONTAINER_KAFKA + " /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 "
                                + "--topic " + Lab.TOPICO_CLIENTES + " --from-beginning --property print.key=true",
                        "docker exec -it " + Lab.CONTAINER_VALKEY + " valkey-cli XREVRANGE " + Lab.STREAM_PRODUTOS + " + - COUNT 3",
                        "docker exec " + Lab.CONTAINER_SERVER + " curl -s localhost:8080/q/health"),
                "Senhas fixas de estudo, só para este lab: os serviços escutam apenas em 127.0.0.1. Em produção, use senhas fortes, "
                        + "TLS e um ConfigProvider no Connect (a API REST devolve a config dos conectores, inclusive database.password).");
    }

    /** UP, DOWN ou INDISPONIVEL (sem resposta) → ATIVO / DOWN / INDISPONIVEL. */
    private static String estadoServer(RespostaHttp resposta) {
        if (resposta == null || resposta.getJson() == null) {
            return INDISPONIVEL;
        }
        return "UP".equals(JsonUtils.texto(resposta.getJson(), "status")) ? ATIVO : "DOWN";
    }

    private static String versaoDebezium(JsonNode plugins) {
        if (plugins == null) {
            return null;
        }
        for (JsonNode plugin : plugins.values()) {
            if (JsonUtils.texto(plugin, "class") != null && JsonUtils.texto(plugin, "class").startsWith("io.debezium.connector.postgresql")) {
                return JsonUtils.texto(plugin, "version");
            }
        }
        return null;
    }

    private static String juntar(List<String> partes) {
        if (partes.size() <= 1) {
            return String.join("", partes);
        }
        return String.join(", ", partes.subList(0, partes.size() - 1)) + " e " + partes.getLast();
    }
}
