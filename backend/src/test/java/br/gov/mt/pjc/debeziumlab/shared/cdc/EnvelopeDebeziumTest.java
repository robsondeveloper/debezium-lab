package br.gov.mt.pjc.debeziumlab.shared.cdc;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnvelopeDebeziumTest {

    private static final String ENVELOPE = """
            {"schema":{"type":"struct"},"payload":{"before":{"id":7,"nome":"Antes"},"after":{"id":7,"nome":"Depois"},
             "source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab","ts_ms":1797268194288,"snapshot":"false",
                       "db":"loja","schema":"loja","table":"clientes","txId":812,"lsn":29445592},
             "op":"u","ts_ms":1797268194300}}""";

    @Test
    void separaOEnvelopeComSchema() {
        EventoCdcDto e = EnvelopeDebezium.converter("lab.loja.clientes", 0, 41, 0L, "{\"schema\":{},\"payload\":{\"id\":7}}", ENVELOPE, Map.of());
        assertEquals("lab.loja.clientes-0-41", e.id());
        assertEquals(EventoCdcDto.ENVELOPE, e.formato());
        assertTrue(e.schemas());
        assertEquals("u", e.op());
        assertEquals("Antes", e.before().get("nome"));
        assertEquals("Depois", e.after().get("nome"));
        assertEquals(Map.of("id", 7), e.chave());
        assertEquals("7", e.idChave());
        assertEquals("lab", e.source().conector());
        assertEquals(812L, e.source().txId());
        assertEquals("0/1C14DD8", e.source().lsnTexto());
        assertEquals("clientes", e.source().tabela());
        assertEquals(1797268194300L, e.tsMs());
        assertEquals(ENVELOPE.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, e.bytes());
    }

    @Test
    void insertSemSchemaTemBeforeNulo() {
        EventoCdcDto e = EnvelopeDebezium.converter("lab-server.loja.produtos", 0, 0, 0L, "{\"id\":1}",
                "{\"before\":null,\"after\":{\"id\":1},\"source\":{\"name\":\"lab-server\",\"snapshot\":\"last\"},\"op\":\"r\"}", Map.of());
        assertFalse(e.schemas());
        assertNull(e.before());
        assertEquals("r", e.op());
        assertEquals("last", e.source().snapshot());
        assertNull(e.source().lsn());
    }

    @Test
    void tombstoneTemValorNulo() {
        EventoCdcDto e = EnvelopeDebezium.converter("lab.loja.clientes", 0, 42, 0L, "{\"id\":7}", null, Map.of());
        assertEquals(EventoCdcDto.TOMBSTONE, e.formato());
        assertEquals(0, e.bytes());
        assertNull(e.op());
        assertEquals("7", e.idChave());
    }

    @Test
    void registroAchatadoPeloUnwrap() {
        EventoCdcDto e = EnvelopeDebezium.converter("lab-transformado.clientes", 0, 3, 0L, "{\"id\":3}",
                "{\"id\":3,\"email\":\"************\",\"__deleted\":\"false\",\"__op\":\"u\",\"__source_ts_ms\":1797268194288}", Map.of());
        assertEquals(EventoCdcDto.PLANO, e.formato());
        assertEquals("u", e.op());
        assertEquals(1797268194288L, e.tsMs());
        assertEquals("************", e.campo("email"));
    }

    @Test
    void eventoDaOutboxTrazOPayload() {
        EventoCdcDto e = EnvelopeDebezium.converter("lab.outbox.pedido", 0, 0, 0L, "31", "{\"pedidoId\":31,\"total\":\"229.80\"}",
                Map.of("tipoEvento", "PedidoCriado"));
        assertEquals(EventoCdcDto.OUTBOX, e.formato());
        assertEquals(31, e.after().get("pedidoId"));
        assertEquals("31", e.idChave());
    }

    @Test
    void lsnNosDoisFormatos() {
        assertEquals("0/1C14DD8", EnvelopeDebezium.lsnTexto(29445592L));
        assertEquals(29445592L, EnvelopeDebezium.lsnNumero("0/1C14DD8"));
        assertEquals("1/0", EnvelopeDebezium.lsnTexto(1L << 32));
        assertEquals(1L << 32, EnvelopeDebezium.lsnNumero("1/0"));
        assertNull(EnvelopeDebezium.lsnNumero("invalido"));
        assertNull(EnvelopeDebezium.lsnTexto(null));
    }
}
