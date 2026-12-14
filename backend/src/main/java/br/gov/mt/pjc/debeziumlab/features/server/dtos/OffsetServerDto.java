package br.gov.mt.pjc.debeziumlab.features.server.dtos;

/** Um campo do hash metadata:debezium:offsets: a partição de origem e o offset (LSN) gravado pelo servidor. */
public record OffsetServerDto(String campo, String valor) {
}
