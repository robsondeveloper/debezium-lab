package br.gov.mt.pjc.debeziumlab.shared.kafka;

/** O cluster não respondeu (brokers parados, sem líder, sem quórum): vira 503 com uma mensagem que orienta o aluno. */
public class KafkaIndisponivelException extends RuntimeException {

    public KafkaIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
