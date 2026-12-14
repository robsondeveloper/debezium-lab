package br.gov.mt.pjc.debeziumlab.features.schema.dtos;

import br.gov.mt.pjc.debeziumlab.features.schema.enums.AcaoSchemaEnum;
import jakarta.validation.constraints.NotNull;

public record AlteracaoSchemaRequestDto(
        @NotNull(message = "Informe a ação: ADICIONAR_TELEFONE, REMOVER_TELEFONE ou ALTERAR_TIPO_TELEFONE") AcaoSchemaEnum acao) {
}
