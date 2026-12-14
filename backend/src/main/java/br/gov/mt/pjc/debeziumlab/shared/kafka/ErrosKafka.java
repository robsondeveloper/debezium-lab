package br.gov.mt.pjc.debeziumlab.shared.kafka;

import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.protocol.Errors;

import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Traduz as exceções do cliente Kafka para o lab: o código de erro do protocolo (o {@code status} da chamada), o status
 * HTTP da resposta (tabela do docs/API.md) e uma dica do que fazer.
 */
public final class ErrosKafka {

    private static final Set<Errors> CONFLITO = Set.of(Errors.TOPIC_ALREADY_EXISTS, Errors.NON_EMPTY_GROUP,
            Errors.CONCURRENT_TRANSACTIONS, Errors.INVALID_TXN_STATE, Errors.PRODUCER_FENCED, Errors.INVALID_PRODUCER_EPOCH,
            Errors.INVALID_RECORD_STATE, Errors.REBALANCE_IN_PROGRESS, Errors.FENCED_INSTANCE_ID, Errors.UNKNOWN_MEMBER_ID,
            Errors.ILLEGAL_GENERATION);
    private static final Set<Errors> INVALIDO = Set.of(Errors.INVALID_PARTITIONS, Errors.INVALID_REPLICATION_FACTOR,
            Errors.INVALID_CONFIG, Errors.INVALID_REQUEST, Errors.POLICY_VIOLATION, Errors.INVALID_TOPIC_EXCEPTION,
            Errors.MESSAGE_TOO_LARGE, Errors.RECORD_LIST_TOO_LARGE, Errors.INVALID_RECORD, Errors.UNSUPPORTED_VERSION,
            Errors.INVALID_REPLICA_ASSIGNMENT, Errors.INVALID_TIMESTAMP, Errors.CORRUPT_MESSAGE, Errors.INVALID_GROUP_ID,
            Errors.UNSUPPORTED_FOR_MESSAGE_FORMAT, Errors.INVALID_COMMIT_OFFSET_SIZE, Errors.INVALID_SHARE_SESSION_EPOCH);
    private static final Set<Errors> NAO_EXISTE = Set.of(Errors.UNKNOWN_TOPIC_OR_PARTITION, Errors.UNKNOWN_TOPIC_ID,
            Errors.GROUP_ID_NOT_FOUND, Errors.TRANSACTIONAL_ID_NOT_FOUND, Errors.RESOURCE_NOT_FOUND, Errors.GROUP_SUBSCRIBED_TO_TOPIC);
    private static final Set<Errors> NEGADO = Set.of(Errors.TOPIC_AUTHORIZATION_FAILED, Errors.GROUP_AUTHORIZATION_FAILED,
            Errors.CLUSTER_AUTHORIZATION_FAILED, Errors.TRANSACTIONAL_ID_AUTHORIZATION_FAILED, Errors.SASL_AUTHENTICATION_FAILED);
    private static final Set<Errors> INDISPONIVEL = Set.of(Errors.NOT_ENOUGH_REPLICAS, Errors.NOT_ENOUGH_REPLICAS_AFTER_APPEND,
            Errors.LEADER_NOT_AVAILABLE, Errors.NOT_LEADER_OR_FOLLOWER, Errors.COORDINATOR_NOT_AVAILABLE, Errors.NOT_COORDINATOR,
            Errors.COORDINATOR_LOAD_IN_PROGRESS, Errors.BROKER_NOT_AVAILABLE, Errors.NETWORK_EXCEPTION, Errors.NOT_CONTROLLER,
            Errors.REPLICA_NOT_AVAILABLE, Errors.KAFKA_STORAGE_ERROR, Errors.FENCED_LEADER_EPOCH, Errors.UNKNOWN_LEADER_EPOCH,
            Errors.OFFSET_NOT_AVAILABLE, Errors.ELECTION_NOT_NEEDED, Errors.ELIGIBLE_LEADERS_NOT_AVAILABLE);

    private ErrosKafka() {
    }

    /** Tira os embrulhos (ExecutionException, CompletionException, KafkaException genérica) e devolve a causa real. */
    public static Throwable causa(Throwable erro) {
        Throwable atual = erro;
        while ((atual instanceof ExecutionException || atual instanceof CompletionException
                || (atual.getClass() == KafkaException.class)) && atual.getCause() != null) {
            atual = atual.getCause();
        }
        return atual;
    }

    /** Código de erro do protocolo (0 = NONE; -1 = UNKNOWN_SERVER_ERROR). */
    public static Errors erro(Throwable erro) {
        Throwable causa = causa(erro);
        if (causa instanceof TimeoutException) {
            return Errors.REQUEST_TIMED_OUT;
        }
        return Errors.forException(causa);
    }

    /** "19 NOT_ENOUGH_REPLICAS: mensagem do broker". */
    public static String descrever(Throwable erro) {
        Errors codigo = erro(erro);
        String mensagem = causa(erro).getMessage();
        return codigo.code() + " " + codigo.name() + (mensagem == null || mensagem.isBlank() ? "" : ": " + mensagem);
    }

    /** Lote expirado: o produtor esconde o erro retriable atrás do delivery.timeout.ms. */
    static final String DICA_PRODUCE_EXPIRADO = " Dica: o produtor reenvia erros temporários até delivery.timeout.ms (8 s aqui) e só "
            + "então desiste com este timeout. O broker está no ar? (docker compose ps; docker compose start kafka)";

    /** Exceção do lab correspondente (o ManipuladorExcecoes transforma em resposta HTTP). */
    public static RuntimeException traduzir(Throwable erro, String operacao, String caminho) {
        Throwable causa = causa(erro);
        if (causa instanceof KafkaRecusadoException || causa instanceof KafkaIndisponivelException || causa instanceof TempoEsgotadoException) {
            return (RuntimeException) causa;
        }
        Errors codigo = erro(causa);
        String mensagem = "O Kafka recusou " + operacao + " em " + caminho + " (" + descrever(causa) + ")." + dica(codigo);
        if (codigo == Errors.REQUEST_TIMED_OUT) {
            String extra = "Produce".equals(operacao) ? DICA_PRODUCE_EXPIRADO : dica(codigo);
            return new TempoEsgotadoException("Tempo esgotado em " + operacao + " (" + caminho + "): " + causa.getMessage() + "." + extra, causa);
        }
        if (codigo == Errors.NETWORK_EXCEPTION || codigo == Errors.BROKER_NOT_AVAILABLE) {
            return new KafkaIndisponivelException(mensagem, causa);
        }
        return new KafkaRecusadoException(codigo, statusHttp(codigo), mensagem, operacao, caminho, causa);
    }

    public static int statusHttp(Errors codigo) {
        if (CONFLITO.contains(codigo)) {
            return 409;
        }
        if (INVALIDO.contains(codigo)) {
            return 400;
        }
        if (NAO_EXISTE.contains(codigo)) {
            return 404;
        }
        if (NEGADO.contains(codigo)) {
            return 403;
        }
        if (INDISPONIVEL.contains(codigo)) {
            return 503;
        }
        if (codigo == Errors.REQUEST_TIMED_OUT) {
            return 504;
        }
        return 502;
    }

    /** Dica didática por código de erro (começa com espaço; vazia quando não há o que dizer). */
    public static String dica(Errors codigo) {
        return switch (codigo) {
            case UNKNOWN_TOPIC_OR_PARTITION, UNKNOWN_TOPIC_ID -> " Dica: o tópico ainda não existe. Os tópicos de CDC nascem com o "
                    + "primeiro evento da tabela (auto.create.topics.enable=true): use Preparar dados e faça uma mudança na tabela.";
            case LEADER_NOT_AVAILABLE, NOT_LEADER_OR_FOLLOWER -> " Dica: o tópico acabou de ser criado; tente de novo em alguns segundos.";
            case REQUEST_TIMED_OUT -> " Dica: o broker está no ar? (docker compose ps; docker compose start kafka)";
            default -> "";
        };
    }
}
