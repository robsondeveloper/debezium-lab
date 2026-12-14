package br.gov.mt.pjc.debeziumlab.features.sistema.enums;

import lombok.Getter;

/** Estado do badge do cabeçalho. */
@Getter
public enum EstadoServidorEnum {
    ATIVO("Postgres, Connect, Debezium Server e Valkey no ar; lab-loja e lab-outbox RUNNING"),
    DEGRADADO("Postgres no ar, mas com o Connect, o Debezium Server ou o Valkey fora, ou um conector do lab parado"),
    INDISPONIVEL("O Postgres não respondeu");

    private final String descricao;

    EstadoServidorEnum(String descricao) {
        this.descricao = descricao;
    }
}
