package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Um tópico de CDC e quantos registros ele tem (offset final). origem = quem escreve nele. */
public record TopicoCdcDto(String nome, long mensagens, String origem) {
}
