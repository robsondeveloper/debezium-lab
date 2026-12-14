package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

public record SinalSnapshotDto(String sinalId, String tabela, int alteracoes, String lsnInicial) {
}
