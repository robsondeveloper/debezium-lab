package br.gov.mt.pjc.debeziumlab.features.outbox.dtos;

public record ResultadoPedidoDto(String modo, Integer pedidoId, boolean pedidoNoBanco, String destinoEvento, String explicacao) {
}
