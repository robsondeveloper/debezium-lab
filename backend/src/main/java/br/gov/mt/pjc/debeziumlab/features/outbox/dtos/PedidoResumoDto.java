package br.gov.mt.pjc.debeziumlab.features.outbox.dtos;

/** Um pedido do banco e quantos eventos dele existem no tópico lab.outbox.pedido. */
public record PedidoResumoDto(int id, int clienteId, String total, String criadoEm, int eventos) {
}
