package br.gov.mt.pjc.debeziumlab.shared.util;

import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Monta, para cada chamada, a <b>CLI equivalente</b> para o aluno colar e repetir:
 *
 * <ul>
 *   <li>Postgres: {@code docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "..."} (psql do container,
 *       sem precisar de cliente no host);</li>
 *   <li>Kafka Connect: {@code curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/... -d '...'};</li>
 *   <li>Kafka: {@code docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-*.sh --bootstrap-server localhost:19092 ...}
 *       (listener INTERNAL, o mesmo broker que o host vê em localhost:29095);</li>
 *   <li>Valkey: {@code docker exec -it debezium-lab-valkey valkey-cli XRANGE <chave> - +};</li>
 *   <li>Debezium Server (só na rede interna): {@code docker exec -it debezium-lab-debezium-server curl -s http://localhost:8080/q/health}.</li>
 * </ul>
 *
 * <p>Valores com espaço, aspas ou caracteres especiais vão entre aspas simples (a aspa simples interna vira
 * {@code '\''}); o SQL vai entre aspas duplas, com {@code \ " $ `} escapados.
 */
public final class CliUtils {

    public static final String BANCO = Lab.BANCO;
    public static final int LIMITE_CORPO_CLI = 4000;
    public static final String SEM_EQUIVALENTE = "# sem equivalente na CLI: ";
    public static final String APROXIMADO = "  # aproximado: ";
    public static final String BOOTSTRAP = "--bootstrap-server localhost:19092";

    /** Caracteres que dispensam aspas no shell. */
    private static final Pattern SEGURO = Pattern.compile("^[A-Za-z0-9._/:=,@+%-]+$");

    private CliUtils() {
    }

    // ------------------------------------------------------------------ Postgres

    /** psql no container, com o SQL numa linha só entre aspas duplas (escapadas para o shell). */
    public static String psql(String sql) {
        return "docker exec -it " + Lab.CONTAINER_POSTGRES + " psql -U lab_admin -d " + BANCO + " -c " + aspasDuplas(umaLinha(sql));
    }

    /** psql interativo no container. */
    public static String psqlInterativo() {
        return "docker exec -it " + Lab.CONTAINER_POSTGRES + " psql -U lab_admin -d " + BANCO;
    }

    /**
     * Texto entre aspas duplas para o shell (bash/zsh): dentro delas, {@code \}, {@code "}, {@code $} e a crase
     * continuam especiais e ganham uma barra na frente.
     */
    public static String aspasDuplas(String texto) {
        StringBuilder saida = new StringBuilder(texto.length() + 8).append('"');
        for (char c : texto.toCharArray()) {
            if (c == '\\' || c == '"' || c == '$' || c == '`') {
                saida.append('\\');
            }
            saida.append(c);
        }
        return saida.append('"').toString();
    }

    /** Junta as linhas e tira comentários de linha inteira ("-- ..."), para caber num -c. */
    public static String umaLinha(String sql) {
        StringBuilder saida = new StringBuilder();
        for (String linha : sql.split("\\R")) {
            String limpa = linha.strip();
            if (limpa.isEmpty() || limpa.startsWith("--")) {
                continue;
            }
            if (!saida.isEmpty()) {
                saida.append(' ');
            }
            saida.append(limpa);
        }
        return saida.toString();
    }

    // ------------------------------------------------------------------ Kafka Connect

    /**
     * "curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-loja/config -d '{...}'".
     * O corpo chega aqui já mascarado (database.password como lab_••••).
     */
    public static String curlConnect(String metodo, String caminho, String corpo) {
        StringBuilder linha = new StringBuilder("curl -s");
        if (!"GET".equals(metodo)) {
            linha.append(" -X ").append(metodo);
        }
        if (corpo != null && !corpo.isEmpty()) {
            linha.append(" -H 'Content-Type: application/json'");
        }
        String url = Lab.CONNECT_HOST + caminho;
        linha.append(' ').append(url.contains("?") || url.contains("&") ? "'" + url.replace("'", "'\\''") + "'" : url);
        if (corpo != null && !corpo.isEmpty()) {
            if (corpo.length() > LIMITE_CORPO_CLI) {
                linha.append(" -d @corpo.json  # corpo de ").append(corpo.length()).append(" caracteres: salve o campo corpo em corpo.json");
            } else {
                linha.append(" -d ").append(aspasSimples(corpo));
            }
        }
        return linha.toString();
    }

    // ------------------------------------------------------------------ Kafka

    /** "docker exec -it debezium-lab-kafka /opt/kafka/bin/<script> --bootstrap-server localhost:19092 <argumentos>". */
    public static String kafka(String script, String argumentos) {
        return "docker exec -it " + Lab.CONTAINER_KAFKA + " /opt/kafka/bin/" + script + " " + BOOTSTRAP
                + (argumentos == null || argumentos.isBlank() ? "" : " " + argumentos);
    }

    /** Lê o tópico desde o começo mostrando a chave (o timeout encerra quando não chega mais nada). */
    public static String consumir(String topico) {
        return kafka("kafka-console-consumer.sh", "--topic " + aspas(topico)
                + " --from-beginning --formatter-property print.key=true --timeout-ms 5000");
    }

    /** Acompanha o tópico ao vivo, com chave e headers (a forma do SSE). */
    public static String acompanhar(String topico) {
        return kafka("kafka-console-consumer.sh", "--topic " + aspas(topico)
                + " --from-beginning --formatter-property print.key=true");
    }

    /** Offset final de cada partição. */
    public static String offsets(String topico) {
        return kafka("kafka-get-offsets.sh", "--topic " + aspas(topico) + " --time -1");
    }

    public static String listarTopicos() {
        return kafka("kafka-topics.sh", "--list");
    }

    /** echo 'chave|valor' | docker exec -i ... kafka-console-producer.sh ... (headers: printf com TAB). */
    public static String produzir(String topico, String chave, String valor, Map<String, String> headers) {
        String separador = "|";
        String texto = (chave == null ? "" : chave + separador) + (valor == null ? "NULL" : valor.replace("\n", " "));
        StringBuilder argumentos = new StringBuilder("--topic ").append(aspas(topico));
        if (chave != null) {
            argumentos.append(" --reader-property parse.key=true --reader-property key.separator='").append(separador).append('\'');
        }
        String entrada;
        if (headers != null && !headers.isEmpty()) {
            StringBuilder lista = new StringBuilder();
            headers.forEach((nome, conteudo) -> lista.append(lista.isEmpty() ? "" : ",").append(nome).append(':').append(conteudo));
            argumentos.append(" --reader-property parse.headers=true");
            entrada = "printf '%s\\t%s\\n' " + aspas(lista.toString()) + " " + aspas(texto);
        } else {
            entrada = "echo " + aspas(texto);
        }
        return entrada + " | docker exec -i " + Lab.CONTAINER_KAFKA + " /opt/kafka/bin/kafka-console-producer.sh " + BOOTSTRAP + " " + argumentos;
    }

    // ------------------------------------------------------------------ Valkey e Debezium Server

    /** "docker exec -it debezium-lab-valkey valkey-cli XRANGE lab-server.loja.produtos - +". */
    public static String valkey(String... argumentos) {
        StringBuilder linha = new StringBuilder("docker exec -it " + Lab.CONTAINER_VALKEY + " valkey-cli");
        for (String argumento : argumentos) {
            linha.append(' ').append(aspas(argumento));
        }
        return linha.toString();
    }

    /** O Debezium Server não publica porta no host: o curl roda dentro do container. */
    public static String server(String caminho) {
        return "docker exec -it " + Lab.CONTAINER_SERVER + " curl -s http://localhost:8080" + caminho;
    }

    // ------------------------------------------------------------------ apoio

    public static String semEquivalente(String explicacao) {
        return SEM_EQUIVALENTE + explicacao;
    }

    /** "comando  # aproximado: motivo": o comando vem primeiro para poder ser colado. */
    public static String aproximado(String comando, String motivo) {
        return comando + APROXIMADO + motivo;
    }

    /** Valor entre aspas simples quando necessário: a aspa simples interna vira '\'' (fecha, aspa escapada, reabre). */
    public static String aspas(String valor) {
        if (valor == null) {
            return "''";
        }
        if (!valor.isEmpty() && SEGURO.matcher(valor).matches()) {
            return valor;
        }
        return aspasSimples(valor);
    }

    /** Texto entre aspas simples para o shell ('...'), com ' trocada por '\''. */
    public static String aspasSimples(String texto) {
        return "'" + texto.replace("'", "'\\''") + "'";
    }
}
