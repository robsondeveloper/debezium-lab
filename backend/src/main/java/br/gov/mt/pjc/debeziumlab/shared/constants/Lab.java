package br.gov.mt.pjc.debeziumlab.shared.constants;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Nomes de tudo o que o laboratório cria (publications, slots, conectores, tópicos, streams) e os endereços que
 * aparecem na CLI equivalente. Centralizados aqui para que a preparação, os services e os testes usem exatamente
 * os mesmos identificadores.
 */
public final class Lab {

    private Lab() {
    }

    // Endereços do HOST (CLI equivalente e credenciais, para o aluno colar e repetir)
    public static final String CONNECT_HOST = "http://localhost:28083";
    public static final String KAFKA_HOST = "localhost:29095";
    public static final String POSTGRES_HOST = "localhost:25436";
    public static final String VALKEY_HOST = "localhost:36379";
    public static final String BACKEND_HOST = "http://localhost:29080";
    public static final String FRONTEND_HOST = "http://localhost:25200";

    // Containers (iguais ao docker-compose.yml)
    public static final String CONTAINER_POSTGRES = "debezium-lab-postgres";
    public static final String CONTAINER_KAFKA = "debezium-lab-kafka";
    public static final String CONTAINER_CONNECT = "debezium-lab-connect";
    public static final String CONTAINER_VALKEY = "debezium-lab-valkey";
    public static final String CONTAINER_SERVER = "debezium-lab-debezium-server";

    // Banco
    public static final String BANCO = "loja";
    public static final String SCHEMA = "loja";
    public static final String USUARIO_CDC = "lab_cdc";

    // Prefixos
    public static final String PREFIXO_CONECTOR = "lab-";
    public static final String PREFIXO_SLOT = "lab_";
    public static final String PREFIXO_TOPICO = "lab.";
    public static final String PREFIXO_TOPICO_TRANSFORMADO = "lab-transformado.";
    public static final String PREFIXO_STREAM = "lab-server.";

    // Conectores
    public static final String CONECTOR_LOJA = "lab-loja";
    public static final String CONECTOR_OUTBOX = "lab-outbox";
    public static final String CONECTOR_TRANSFORMADO = "lab-transformado";
    public static final List<String> CONECTORES = List.of(CONECTOR_LOJA, CONECTOR_OUTBOX, CONECTOR_TRANSFORMADO);

    // Slots (um por consumidor)
    public static final String SLOT_LOJA = "lab_loja";
    public static final String SLOT_OUTBOX = "lab_outbox";
    public static final String SLOT_TRANSFORMADO = "lab_transformado";
    public static final String SLOT_SERVER = "lab_server";
    public static final String SLOT_ESPIAO = "lab_espiar";

    // Publications
    public static final String PUB_LOJA = "lab_loja";
    public static final String PUB_OUTBOX = "lab_outbox";
    public static final String PUB_TRANSFORMADO = "lab_transformado";
    /** Criada pelo init.sql (o Debezium Server sobe antes do backend); o recriar nunca apaga. */
    public static final String PUB_SERVER = "lab_server_pub";

    // Tabelas
    public static final String CLIENTES = "loja.clientes";
    public static final String PRODUTOS = "loja.produtos";
    public static final String PEDIDOS = "loja.pedidos";
    public static final String ITENS = "loja.itens_pedido";
    public static final String OUTBOX = "loja.outbox";
    public static final String SINAIS = "loja.debezium_signal";
    public static final List<String> TABELAS_LOJA = List.of(CLIENTES, PRODUTOS, PEDIDOS, ITENS);
    /** Tabelas cuja REPLICA IDENTITY a tela pode trocar. */
    public static final List<String> TABELAS_IDENTIDADE = List.of("clientes", "produtos", "pedidos", "itens_pedido");

    // Tópicos
    public static final String TOPICO_CLIENTES = "lab.loja.clientes";
    public static final String TOPICO_PRODUTOS = "lab.loja.produtos";
    public static final String TOPICO_PEDIDOS = "lab.loja.pedidos";
    public static final String TOPICO_ITENS = "lab.loja.itens_pedido";
    public static final String TOPICO_OUTBOX = "lab.outbox.pedido";
    public static final String TOPICO_TRANSFORMADO = "lab-transformado.clientes";
    public static final String TOPICO_HEARTBEAT = "__debezium-heartbeat.lab";
    public static final List<String> TOPICOS_CONNECT = List.of("lab-connect-configs", "lab-connect-offsets", "lab-connect-status");
    /** Tópicos que o consumidor de CDC lê (descobertos por padrão de nome). */
    public static final Pattern PADRAO_TOPICOS_CDC = Pattern.compile("^(lab\\.|lab-transformado\\.).+");

    // Valkey
    public static final String STREAM_PRODUTOS = "lab-server.loja.produtos";
    public static final String STREAM_CLIENTES = "lab-server.loja.clientes";
    public static final String CHAVE_OFFSETS_SERVER = "metadata:debezium:offsets";

    // Outbox
    public static final String AGREGADO_PEDIDO = "pedido";
    public static final String EVENTO_PEDIDO_CRIADO = "PedidoCriado";

    /** Tópico de CDC é do lab (o recriar apaga): lab.* ou lab-transformado.* */
    public static boolean topicoDoLab(String nome) {
        return nome != null && PADRAO_TOPICOS_CDC.matcher(nome).matches();
    }

    /** De onde vêm os eventos de um tópico (aparece na tela). */
    public static String origemTopico(String topico) {
        if (topico.startsWith(PREFIXO_TOPICO_TRANSFORMADO)) {
            return "conector " + CONECTOR_TRANSFORMADO;
        }
        if (topico.startsWith("lab.outbox.")) {
            return "conector " + CONECTOR_OUTBOX + " (EventRouter) e o dual write";
        }
        if (topico.startsWith("lab.loja.")) {
            return "conector " + CONECTOR_LOJA;
        }
        return "?";
    }

    /** Quem usa cada slot (aparece na tela). */
    public static String donoSlot(String slot) {
        return switch (slot) {
            case SLOT_LOJA -> "conector " + CONECTOR_LOJA;
            case SLOT_OUTBOX -> "conector " + CONECTOR_OUTBOX;
            case SLOT_TRANSFORMADO -> "conector " + CONECTOR_TRANSFORMADO;
            case SLOT_SERVER -> "Debezium Server";
            case SLOT_ESPIAO -> "módulo 2 (espião)";
            default -> "desconhecido";
        };
    }

    /** Mapa com ordem previsível (Map.of embaralha): aparece igual no terminal e na CLI. */
    public static Map<String, String> mapa(String... pares) {
        Map<String, String> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put(pares[i], pares[i + 1]);
        }
        return mapa;
    }
}
