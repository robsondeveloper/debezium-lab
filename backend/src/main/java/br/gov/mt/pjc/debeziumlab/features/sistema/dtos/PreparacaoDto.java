package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

import java.util.List;

/** Resultado do preparar (ou do recriar). */
public record PreparacaoDto(List<PassoPreparacaoDto> passos) {
}
