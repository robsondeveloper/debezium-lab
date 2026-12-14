package br.gov.mt.pjc.debeziumlab.features.server.dtos;

import java.util.List;

/** estado: UP | DOWN | INDISPONIVEL (o servidor não respondeu). */
public record SaudeServerDto(String estado, List<CheckDto> checks) {
}
