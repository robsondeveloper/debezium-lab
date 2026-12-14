package br.gov.mt.pjc.debeziumlab.features.conectores.dtos;

import java.util.List;
import java.util.Map;

/**
 * As duas posições do CDC: o offset que o Connect guarda (tópico lab-connect-offsets, KIP-875) e a posição
 * confirmada no slot do Postgres.
 */
public record OffsetsConectorDto(List<Map<String, Object>> offsets, String lsn, Long lsnNumero, String slot, String slotConfirmado) {
}
