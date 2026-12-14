package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados de um cliente para INSERT ou UPDATE. */
public record ClienteRequestDto(
        @NotBlank(message = "Informe o nome") @Size(max = 120, message = "Nome com até 120 caracteres") String nome,
        @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 160, message = "E-mail com até 160 caracteres") String email,
        @NotBlank(message = "Informe a cidade") @Size(max = 80, message = "Cidade com até 80 caracteres") String cidade) {
}
