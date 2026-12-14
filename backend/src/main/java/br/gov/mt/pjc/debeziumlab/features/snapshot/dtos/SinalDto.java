package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

/** Uma linha de loja.debezium_signal: o sinal enviado (execute-snapshot) ou as marcas de janela gravadas pelo conector. */
public record SinalDto(String id, String tipo, String dados) {
}
