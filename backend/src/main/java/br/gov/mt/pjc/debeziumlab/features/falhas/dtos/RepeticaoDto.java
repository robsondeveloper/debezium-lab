package br.gov.mt.pjc.debeziumlab.features.falhas.dtos;

/** Um evento que apareceu mais de uma vez (mesma chave e LSN): entrega at-least-once. */
public record RepeticaoDto(String chave, long lsn, int vezes) {
}
