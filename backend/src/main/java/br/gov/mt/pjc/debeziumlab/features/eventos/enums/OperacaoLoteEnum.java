package br.gov.mt.pjc.debeziumlab.features.eventos.enums;

import lombok.Getter;

@Getter
public enum OperacaoLoteEnum {
    ALTERAR_PRODUTOS("loja.produtos", "lab.loja.produtos", "UPDATE estoque + 1 em produtos sorteados"),
    INSERIR_CLIENTES("loja.clientes", "lab.loja.clientes", "INSERT de clientes de exemplo");

    private final String tabela;
    private final String topico;
    private final String descricao;

    OperacaoLoteEnum(String tabela, String topico, String descricao) {
        this.tabela = tabela;
        this.topico = topico;
        this.descricao = descricao;
    }
}
