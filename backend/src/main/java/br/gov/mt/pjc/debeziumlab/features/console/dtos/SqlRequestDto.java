package br.gov.mt.pjc.debeziumlab.features.console.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SqlRequestDto(@NotBlank(message = "Informe o SQL") @Size(max = 20000, message = "SQL com até 20.000 caracteres") String sql) {
}
