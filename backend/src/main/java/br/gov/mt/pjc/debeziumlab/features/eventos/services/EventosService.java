package br.gov.mt.pjc.debeziumlab.features.eventos.services;

import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.TopicoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.ConsumidorCdc;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Fluxo SSE e histórico dos eventos de CDC (lidos pelo {@link ConsumidorCdc}) e a lista dos tópicos. */
@ApplicationScoped
public class EventosService {

    @Inject
    ConsumidorCdc consumidor;

    @Inject
    LeitorTopicos leitor;

    public Multi<EventoCdcDto> fluxo(String topicos) {
        Set<String> nomes = new LinkedHashSet<>();
        if (topicos != null && !topicos.isBlank()) {
            for (String nome : topicos.split(",")) {
                nomes.add(nome.trim());
            }
        }
        return consumidor.fluxo(nomes);
    }

    public List<EventoCdcDto> recentes(String topico, int quantidade) {
        return consumidor.recentes(topico, quantidade);
    }

    public List<TopicoCdcDto> topicos() {
        List<TopicoCdcDto> lista = new ArrayList<>();
        leitor.mensagens(leitor.topicosCdc()).forEach((nome, total) -> lista.add(new TopicoCdcDto(nome, total, Lab.origemTopico(nome))));
        return lista;
    }
}
