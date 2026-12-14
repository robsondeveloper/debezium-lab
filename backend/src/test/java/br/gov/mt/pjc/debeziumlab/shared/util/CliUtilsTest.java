package br.gov.mt.pjc.debeziumlab.shared.util;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CliUtilsTest {

    @Test
    void psqlEmUmaLinhaComAspasEscapadas() {
        assertEquals("docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c \"SELECT \\\"id\\\" FROM loja.clientes WHERE nome = 'Ana'\"",
                CliUtils.psql("SELECT \"id\"\n  -- comentário\n  FROM loja.clientes\nWHERE nome = 'Ana'"));
    }

    @Test
    void curlDoConnect() {
        assertEquals("curl -s http://localhost:28083/connectors/lab-loja/status", CliUtils.curlConnect("GET", "/connectors/lab-loja/status", null));
        assertEquals("curl -s 'http://localhost:28083/connectors?expand=status'", CliUtils.curlConnect("GET", "/connectors?expand=status", null));
        assertEquals("curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-loja/config -d '{\"a\":\"it'\\''s\"}'",
                CliUtils.curlConnect("PUT", "/connectors/lab-loja/config", "{\"a\":\"it's\"}"));
    }

    @Test
    void kafkaEValkey() {
        assertTrue(CliUtils.acompanhar("lab.loja.clientes").startsWith(
                "docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes"));
        assertEquals("docker exec -it debezium-lab-valkey valkey-cli XREVRANGE lab-server.loja.produtos + - COUNT 10",
                CliUtils.valkey("XREVRANGE", "lab-server.loja.produtos", "+", "-", "COUNT", "10"));
        assertEquals("docker exec -it debezium-lab-debezium-server curl -s http://localhost:8080/q/health", CliUtils.server("/q/health"));
        assertTrue(CliUtils.produzir("lab.outbox.pedido", "3", "{}", Map.of("origem", "dual-write")).contains("parse.headers=true"));
    }
}
