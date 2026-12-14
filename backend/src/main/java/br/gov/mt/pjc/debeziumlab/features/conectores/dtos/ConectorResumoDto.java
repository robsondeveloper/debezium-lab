package br.gov.mt.pjc.debeziumlab.features.conectores.dtos;

import java.util.List;

/** Estado do conector e das tarefas, mais o slot e o prefixo de tópicos da config. estado null = sem status ainda. */
public record ConectorResumoDto(String nome, String estado, List<TarefaConectorDto> tarefas, String tipo, String slot, String topicoPrefixo) {
}
