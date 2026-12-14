package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

/** REPLICA IDENTITY de uma tabela: DEFAULT (before só com a chave), FULL (before completo), NOTHING ou INDEX. */
public record IdentidadeDto(String tabela, String modo) {
}
