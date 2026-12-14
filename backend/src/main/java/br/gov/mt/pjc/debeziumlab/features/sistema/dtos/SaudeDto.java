package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Badge de status: ATIVO, DEGRADADO ou INDISPONIVEL, com a versão do Debezium. */
public record SaudeDto(String estado, String versao, double latenciaMs, String detalhe) {
}
