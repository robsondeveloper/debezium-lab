package br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos;

/** mascararEmail: column.mask.with.12.chars no e-mail; schemasJson: value.converter.schemas.enable. */
public record TransformacaoRequestDto(boolean mascararEmail, boolean schemasJson) {
}
