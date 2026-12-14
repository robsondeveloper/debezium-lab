package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import java.util.Map;

/** Uma linha de loja.produtos. preco em texto decimal ("41.90"), como o Debezium envia com decimal.handling.mode=string. */
public record ProdutoDto(Integer id, String sku, String nome, String preco, Integer estoque) {

    public static ProdutoDto de(Map<String, Object> linha) {
        return new ProdutoDto(((Number) linha.get("id")).intValue(), (String) linha.get("sku"), (String) linha.get("nome"),
                String.valueOf(linha.get("preco")), ((Number) linha.get("estoque")).intValue());
    }
}
