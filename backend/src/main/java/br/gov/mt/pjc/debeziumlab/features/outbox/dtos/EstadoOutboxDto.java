package br.gov.mt.pjc.debeziumlab.features.outbox.dtos;

import java.util.List;

/** Conciliação banco x tópico: pedidosSemEvento = pedidos que existem e nunca viraram evento (dual write que caiu). */
public record EstadoOutboxDto(String topico, long linhasOutbox, int eventosNoTopico, List<PedidoResumoDto> pedidos, List<Integer> pedidosSemEvento) {
}
