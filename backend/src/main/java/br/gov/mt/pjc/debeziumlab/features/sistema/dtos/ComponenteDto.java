package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Uma peça do pipeline (Postgres, Kafka Connect, Debezium Server, Valkey): ATIVO ou INDISPONIVEL. */
public record ComponenteDto(String nome, String estado, String detalhe) {
}
