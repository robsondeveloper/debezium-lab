package br.gov.mt.pjc.debeziumlab.features.conectores.dtos;

/** Um campo da config do conector com a explicação didática (null quando não há). Senhas vêm mascaradas. */
public record CampoConfigDto(String chave, String valor, String explicacao) {
}
