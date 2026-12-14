package br.gov.mt.pjc.debeziumlab.features.falhas.dtos;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;

import java.util.List;

/** Amostra para o roteiro de falhas: WAL retido por slot, conectores (ou Connect fora) e limites de retenção. */
public record EstadoFalhasDto(String lsnAtual, List<SlotDto> slots, boolean connectDisponivel, List<ConectorResumoDto> conectores, int heartbeatMs,
                              String maxSlotWalKeepSize, String amostradoEm) {
}
