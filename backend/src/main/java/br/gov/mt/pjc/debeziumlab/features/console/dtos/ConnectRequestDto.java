package br.gov.mt.pjc.debeziumlab.features.console.dtos;

import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConnectRequestDto(
        @NotBlank(message = "Informe o método") @Pattern(regexp = Padroes.METODO_HTTP, message = Padroes.MENSAGEM_METODO_HTTP) String metodo,
        @NotBlank(message = "Informe o caminho") @Pattern(regexp = Padroes.CAMINHO_CONNECT, message = Padroes.MENSAGEM_CAMINHO_CONNECT) String caminho,
        @Size(max = 20000, message = "Corpo com até 20.000 caracteres") String corpo) {
}
