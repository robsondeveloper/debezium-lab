package br.gov.mt.pjc.debeziumlab.shared.kafka;

/** O cliente desistiu de esperar (metadados, ack, coordenador): vira 504. */
public class TempoEsgotadoException extends RuntimeException {

    public TempoEsgotadoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
