package br.gov.mt.pjc.debeziumlab.features.falhas.dtos;

import java.util.List;

public record ConferenciaDto(String topico, long lsnInicial, long lsnFinal, int eventosNoIntervalo, int unicos, int duplicados,
                             List<RepeticaoDto> exemplos) {
}
