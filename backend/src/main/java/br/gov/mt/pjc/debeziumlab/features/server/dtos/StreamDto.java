package br.gov.mt.pjc.debeziumlab.features.server.dtos;

/** Um stream do Valkey escrito pelo Debezium Server (um por tabela: o nome é o do tópico). */
public record StreamDto(String chave, long tamanho, String primeiroId, String ultimoId, long grupos) {
}
