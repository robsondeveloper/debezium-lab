package br.gov.mt.pjc.debeziumlab.features.server.dtos;

import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;

/** O mesmo UPDATE pelos dois caminhos: Kafka Connect → Kafka e Debezium Server → Valkey (null se não chegou). */
public record ComparacaoServerDto(int produtoId, EventoCdcDto kafka, EntradaStreamDto valkey, int bytesKafka, int bytesValkey) {
}
