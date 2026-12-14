package br.gov.mt.pjc.debeziumlab.features.server.dtos;

import java.util.List;

public record EstadoServerDto(SaudeServerDto saude, List<StreamDto> streams, List<OffsetServerDto> offsets) {
}
