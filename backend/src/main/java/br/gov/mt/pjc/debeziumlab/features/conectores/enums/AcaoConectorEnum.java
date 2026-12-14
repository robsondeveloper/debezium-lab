package br.gov.mt.pjc.debeziumlab.features.conectores.enums;

import lombok.Getter;

/** Ações de ciclo de vida do conector na API REST do Connect e o estado esperado depois de cada uma. */
@Getter
public enum AcaoConectorEnum {
    PAUSAR("pause", "PAUSED", "As tarefas param de ler o WAL, mas continuam alocadas; o slot fica inativo"),
    RETOMAR("resume", "RUNNING", "As tarefas voltam a ler o WAL de onde pararam (offset + slot)"),
    PARAR("stop", "STOPPED", "Desliga as tarefas e libera os recursos; a config e os offsets ficam guardados (KIP-875)");

    private final String caminho;
    private final String estadoEsperado;
    private final String descricao;

    AcaoConectorEnum(String caminho, String estadoEsperado, String descricao) {
        this.caminho = caminho;
        this.estadoEsperado = estadoEsperado;
        this.descricao = descricao;
    }
}
