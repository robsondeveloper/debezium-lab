package br.gov.mt.pjc.debeziumlab.features.outbox.enums;

/** DUAL_WRITE: grava no banco e publica no Kafka (duas escritas sem transação comum). OUTBOX: só o banco. */
public enum ModoPedidoEnum {
    DUAL_WRITE,
    OUTBOX
}
