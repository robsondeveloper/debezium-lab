package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;

import java.util.List;

/** Visão do pipeline inteiro para a tela Início. */
public record StatusDto(String versaoDebezium, String versaoConnect, String versaoPostgres, String walLevel, String lsnAtual,
                        List<ComponenteDto> componentes, List<PluginDto> plugins, List<ConectorResumoDto> conectores, List<SlotDto> slots,
                        List<PublicationDto> publications, List<TopicoCdcDto> topicos) {
}
