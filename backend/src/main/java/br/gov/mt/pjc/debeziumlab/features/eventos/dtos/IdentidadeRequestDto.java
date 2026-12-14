package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import br.gov.mt.pjc.debeziumlab.features.eventos.enums.ModoIdentidadeEnum;
import jakarta.validation.constraints.NotNull;

public record IdentidadeRequestDto(@NotNull(message = "Informe o modo: DEFAULT ou FULL") ModoIdentidadeEnum modo) {
}
