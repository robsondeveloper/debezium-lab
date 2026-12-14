package br.gov.mt.pjc.debeziumlab.shared.kafka;

import lombok.Getter;
import org.apache.kafka.common.protocol.Errors;

/** O Kafka respondeu com um código de erro do protocolo (TOPIC_ALREADY_EXISTS, NOT_ENOUGH_REPLICAS...). */
@Getter
public class KafkaRecusadoException extends RuntimeException {

    private final Errors erro;
    private final int statusHttp;
    private final String operacao;
    private final String caminho;

    public KafkaRecusadoException(Errors erro, int statusHttp, String mensagem, String operacao, String caminho, Throwable causa) {
        super(mensagem, causa);
        this.erro = erro;
        this.statusHttp = statusHttp;
        this.operacao = operacao;
        this.caminho = caminho;
    }
}
