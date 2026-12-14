package br.gov.mt.pjc.debeziumlab.features.schema.dtos;

import java.util.List;

public record BuscaDdlDto(List<String> topicos, int eventosLidos, int eventosDdl, String explicacao) {
}
