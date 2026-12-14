package br.gov.mt.pjc.debeziumlab.features.conectores.dtos;

/** Uma tarefa do conector (o conector Postgres tem sempre uma: tasks.max=1). trace = stack trace quando FAILED. */
public record TarefaConectorDto(int id, String estado, String trace) {
}
