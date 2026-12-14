package br.gov.mt.pjc.debeziumlab.features.console.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BloqueiosConsoleTest {

    @Test
    void bloqueiaOQueEstragariaOLab() {
        for (String sql : new String[]{"DROP DATABASE loja", "alter system set wal_level = minimal", "SELECT pg_drop_replication_slot('lab_server')",
                "select pg_drop_replication_slot('meu_slot')", "DROP ROLE lab_cdc", "SELECT pg_terminate_backend(42)", "COPY t TO PROGRAM 'id'",
                "SELECT pg_drop_replication_slot(slot_name) FROM pg_replication_slots"}) {
            assertThrows(ConsoleBloqueadoException.class, () -> ConsoleService.verificar(sql), sql);
        }
    }

    @Test
    void permiteOResto() {
        for (String sql : new String[]{"SELECT * FROM pg_replication_slots", "SELECT pg_drop_replication_slot('lab_espiar')",
                "SELECT 'DROP DATABASE' AS texto", "-- ALTER SYSTEM\nSELECT 1", "ALTER TABLE loja.clientes REPLICA IDENTITY FULL"}) {
            assertDoesNotThrow(() -> ConsoleService.verificar(sql), sql);
        }
    }
}
