package br.gov.mt.pjc.debeziumlab.features.outbox.dtos;

import br.gov.mt.pjc.debeziumlab.features.outbox.enums.ModoPedidoEnum;
import jakarta.validation.constraints.NotNull;

/**
 * @param falharAntesDePublicar simula o processo caindo depois do COMMIT e antes do Produce
 * @param rollback              desfaz a transação em vez de commitar
 */
public record PedidoRequestDto(@NotNull(message = "Informe o modo: DUAL_WRITE ou OUTBOX") ModoPedidoEnum modo, boolean falharAntesDePublicar,
                               boolean rollback) {
}
