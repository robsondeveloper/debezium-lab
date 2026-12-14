package br.gov.mt.pjc.debeziumlab.shared.dtos;

/**
 * Um slot de replicação (pg_replication_slots) com o WAL que ele segura.
 *
 * @param restartLsn     o WAL a partir daqui é retido (o consumidor pode precisar reler)
 * @param confirmadoLsn  confirmed_flush_lsn: até onde o consumidor confirmou
 * @param walRetidoBytes pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)
 * @param walStatus      reserved | extended | unreserved | lost (lost = invalidado pelo max_slot_wal_keep_size)
 * @param dono           quem usa o slot ("conector lab-loja", "Debezium Server"...)
 */
public record SlotDto(String nome, String plugin, boolean ativo, Integer pidAtivo, String restartLsn, String confirmadoLsn,
                      long walRetidoBytes, String walRetido, String walStatus, String dono) {
}
