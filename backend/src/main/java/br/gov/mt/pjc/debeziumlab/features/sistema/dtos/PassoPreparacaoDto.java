package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Um passo do preparar: CRIADO, JA_EXISTIA ou ATUALIZADO. */
public record PassoPreparacaoDto(String descricao, String situacao) {
}
