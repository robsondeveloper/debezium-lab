package br.gov.mt.pjc.debeziumlab.shared.dtos;

import java.util.List;
import java.util.Map;

/**
 * Resultado de um comando: colunas na ordem do SELECT, as linhas como mapas coluna → valor, as linhas
 * afetadas (INSERT/UPDATE/DELETE) e os avisos do servidor (NOTICE, INFO do VACUUM VERBOSE...).
 */
public record TabelaDto(List<String> colunas, List<Map<String, Object>> linhas, Long linhasAfetadas, boolean truncado,
                        List<String> avisos) {

    public static TabelaDto vazia() {
        return new TabelaDto(List.of(), List.of(), null, false, List.of());
    }

    /** Primeira linha (ou mapa vazio). */
    public Map<String, Object> primeira() {
        return linhas.isEmpty() ? Map.of() : linhas.getFirst();
    }

    /** Valor da primeira coluna da primeira linha. */
    public Object valor() {
        return linhas.isEmpty() || colunas.isEmpty() ? null : linhas.getFirst().get(colunas.getFirst());
    }

    public long numero() {
        Object valor = valor();
        return valor instanceof Number n ? n.longValue() : 0L;
    }

    public String texto() {
        Object valor = valor();
        return valor == null ? null : valor.toString();
    }
}
