package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

import java.util.Map;

/** Uma chave cujo último evento no tópico não bate com a linha do banco (topico null = a chave não está no tópico). */
public record DivergenciaDto(String chave, Map<String, Object> banco, Map<String, Object> topico) {
}
