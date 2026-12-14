package br.gov.mt.pjc.debeziumlab.features.schema.enums;

import lombok.Getter;

@Getter
public enum AcaoSchemaEnum {
    ADICIONAR_TELEFONE("ALTER TABLE loja.clientes ADD COLUMN telefone text"),
    REMOVER_TELEFONE("ALTER TABLE loja.clientes DROP COLUMN telefone"),
    ALTERAR_TIPO_TELEFONE("ALTER TABLE loja.clientes ALTER COLUMN telefone TYPE varchar(20)");

    private final String sql;

    AcaoSchemaEnum(String sql) {
        this.sql = sql;
    }
}
