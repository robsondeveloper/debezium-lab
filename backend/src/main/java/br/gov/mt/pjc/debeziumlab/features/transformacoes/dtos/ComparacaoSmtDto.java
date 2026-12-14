package br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos;

import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;

/** O mesmo UPDATE visto pelos dois conectores: o envelope completo e o registro transformado (null se não chegou). */
public record ComparacaoSmtDto(int clienteId, EventoCdcDto original, EventoCdcDto transformado, int bytesOriginal, int bytesTransformado) {
}
