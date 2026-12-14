package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** alterarDurante: 10 UPDATEs logo depois do sinal, enquanto as janelas do snapshot incremental são lidas. */
public record SinalSnapshotRequestDto(
        @NotBlank(message = "Informe a tabela") @Pattern(regexp = Padroes.TABELA_CDC, message = Padroes.MENSAGEM_TABELA_CDC) String tabela,
        boolean alterarDurante) {
}
