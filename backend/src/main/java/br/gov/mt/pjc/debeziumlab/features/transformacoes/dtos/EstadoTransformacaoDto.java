package br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;

import java.util.List;

public record EstadoTransformacaoDto(ConectorResumoDto conector, boolean mascararEmail, boolean schemasJson, List<SmtDto> smts,
                                     String topicoOriginal, String topicoTransformado) {
}
