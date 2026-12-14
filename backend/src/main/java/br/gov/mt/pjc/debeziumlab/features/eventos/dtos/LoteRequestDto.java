package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import br.gov.mt.pjc.debeziumlab.features.eventos.enums.OperacaoLoteEnum;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record LoteRequestDto(
        @NotNull(message = "Informe a operação: ALTERAR_PRODUTOS ou INSERIR_CLIENTES") OperacaoLoteEnum operacao,
        @NotNull(message = "Informe a quantidade") @Min(value = 1, message = "Quantidade mínima: 1") @Max(value = 500, message = "Quantidade máxima: 500") Integer quantidade) {
}
