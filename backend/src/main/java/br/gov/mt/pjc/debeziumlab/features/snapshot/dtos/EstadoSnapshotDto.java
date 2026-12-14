package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

import java.util.List;

public record EstadoSnapshotDto(String modoConfigurado, List<ModoSnapshotDto> modos, List<SinalDto> sinais, List<ContagemTabelaDto> tabelas) {
}
