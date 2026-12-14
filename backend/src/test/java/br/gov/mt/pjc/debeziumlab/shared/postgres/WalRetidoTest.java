package br.gov.mt.pjc.debeziumlab.shared.postgres;

import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** WAL retido: bytes legíveis como o pg_size_pretty e o dono de cada slot. */
class WalRetidoTest {

    @Test
    void bytesLegiveis() {
        assertEquals("0 B", ConsultasPostgres.bytesLegiveis(0));
        assertEquals("840 B", ConsultasPostgres.bytesLegiveis(840));
        assertEquals("1 kB", ConsultasPostgres.bytesLegiveis(1024));
        assertEquals("1,5 kB", ConsultasPostgres.bytesLegiveis(1536));
        assertEquals("16 MB", ConsultasPostgres.bytesLegiveis(16L * 1024 * 1024));
        assertEquals("418 kB", ConsultasPostgres.bytesLegiveis(418 * 1024 + 100));
        assertEquals("2 GB", ConsultasPostgres.bytesLegiveis(2L * 1024 * 1024 * 1024));
    }

    @Test
    void slotsDoCatalogo() {
        Map<String, Object> linha = new HashMap<>();
        linha.put("slot_name", "lab_server");
        linha.put("plugin", "pgoutput");
        linha.put("active", false);
        linha.put("active_pid", null);
        linha.put("restart_lsn", "0/1C00000");
        linha.put("confirmed_flush_lsn", "0/1C14DD8");
        linha.put("wal_status", "reserved");
        linha.put("wal_retido_bytes", 16L * 1024 * 1024);
        List<SlotDto> slots = ConsultasPostgres.slots(new TabelaDto(List.of(), List.of(linha), null, false, List.of()));
        SlotDto slot = slots.getFirst();
        assertEquals("Debezium Server", slot.dono());
        assertFalse(slot.ativo());
        assertNull(slot.pidAtivo());
        assertEquals("16 MB", slot.walRetido());
    }
}
