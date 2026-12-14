package br.gov.mt.pjc.debeziumlab.features.conectores.dtos;

import java.util.List;

public record DetalheConectorDto(ConectorResumoDto resumo, List<CampoConfigDto> config, List<String> topicos) {
}
