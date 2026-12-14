package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import java.util.Map;

/** Uma linha de loja.clientes. */
public record ClienteDto(Integer id, String nome, String email, String cidade, String criadoEm) {

    public static ClienteDto de(Map<String, Object> linha) {
        return new ClienteDto(((Number) linha.get("id")).intValue(), (String) linha.get("nome"), (String) linha.get("email"),
                (String) linha.get("cidade"), linha.get("criado_em") == null ? null : String.valueOf(linha.get("criado_em")));
    }
}
