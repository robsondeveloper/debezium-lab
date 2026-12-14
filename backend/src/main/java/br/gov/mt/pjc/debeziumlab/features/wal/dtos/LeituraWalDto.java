package br.gov.mt.pjc.debeziumlab.features.wal.dtos;

import java.util.List;

/**
 * Leitura do slot espião. PEEK (peek_changes) não consome: confirmadoDepois = confirmadoAntes. GET (get_changes)
 * consome: o slot avança e o WAL antes dele pode ser reciclado.
 */
public record LeituraWalDto(String modo, List<MudancaWalDto> mudancas, String confirmadoAntes, String confirmadoDepois) {
}
