package br.gov.mt.pjc.debeziumlab.features.wal.dtos;

/** Uma linha do test_decoding: BEGIN, table loja.x: INSERT/UPDATE/DELETE ..., COMMIT. */
public record MudancaWalDto(String lsn, Long xid, String dados) {
}
