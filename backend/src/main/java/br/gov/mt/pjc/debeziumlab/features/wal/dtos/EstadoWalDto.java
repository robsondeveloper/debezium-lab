package br.gov.mt.pjc.debeziumlab.features.wal.dtos;

import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;

import java.util.List;

/** wal_level, posição atual do WAL, o arquivo de segmento em que ela está e os slots com o WAL que cada um retém. */
public record EstadoWalDto(String walLevel, String lsnAtual, long lsnAtualNumero, String segmentoAtual, List<SlotDto> slots,
                           boolean espiaoExiste) {
}
