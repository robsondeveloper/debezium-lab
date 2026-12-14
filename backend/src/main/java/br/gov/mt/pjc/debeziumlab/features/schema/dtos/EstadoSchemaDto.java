package br.gov.mt.pjc.debeziumlab.features.schema.dtos;

import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;

import java.util.List;

/** Colunas de loja.clientes no catálogo e os campos que o último evento de lab.loja.clientes trouxe. */
public record EstadoSchemaDto(List<ColunaDto> colunas, boolean temTelefone, EventoCdcDto ultimoEvento, List<String> camposNoUltimoEvento) {
}
