package br.gov.mt.pjc.debeziumlab.shared.cdc;

/**
 * Bloco {@code source} do envelope Debezium: de onde e quando veio a mudança.
 *
 * @param conector topic.prefix do conector (lab, lab-server, lab-transformado)
 * @param lsn      posição da mudança no WAL (número), a mesma do {@code pg_current_wal_lsn()}
 * @param lsnTexto o mesmo LSN no formato do Postgres ("0/1C14DD8")
 * @param snapshot "false" no streaming; "true", "first", "last", "first_in_data_collection" no snapshot inicial;
 *                 "incremental" no snapshot incremental
 * @param tsMs     quando a transação foi commitada no banco
 */
public record FonteEventoDto(String conector, Long lsn, String lsnTexto, Long txId, String schema, String tabela, String snapshot,
                             Long tsMs) {
}
