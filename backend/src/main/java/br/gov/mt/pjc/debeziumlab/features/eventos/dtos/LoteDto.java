package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import java.util.List;

/** Mudanças geradas em série (uma transação cada) e o intervalo de LSN que elas ocupam no WAL. */
public record LoteDto(String operacao, int quantidade, String tabela, String topico, List<Integer> ids, String lsnInicial,
                      long lsnInicialNumero, String lsnFinal, long lsnFinalNumero) {
}
