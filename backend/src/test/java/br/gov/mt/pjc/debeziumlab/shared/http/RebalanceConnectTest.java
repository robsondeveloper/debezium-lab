package br.gov.mt.pjc.debeziumlab.shared.http;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Quais respostas do Connect são um rebalance passageiro (e merecem nova tentativa). */
class RebalanceConnectTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static RespostaHttp resposta(int status, String corpo) {
        return new RespostaHttp(status, corpo.getBytes(StandardCharsets.UTF_8), corpo, JSON.readTree(corpo), Map.of(), 1.0);
    }

    @Test
    void rebalanceDoWorkerEhPassageiro() {
        assertTrue(ConnectClient.emRebalance(resposta(500,
                "{\"error_code\":500,\"message\":\"Request cannot be completed because a rebalance is expected\"}")));
        assertTrue(ConnectClient.emRebalance(resposta(409,
                "{\"error_code\":409,\"message\":\"Cannot complete request momentarily due to stale configuration (typically caused by a concurrent config change)\"}")));
    }

    @Test
    void outrosErrosNaoSaoRepetidos() {
        assertFalse(ConnectClient.emRebalance(resposta(404, "{\"error_code\":404,\"message\":\"Connector lab-x not found\"}")));
        assertFalse(ConnectClient.emRebalance(resposta(400,
                "{\"error_code\":400,\"message\":\"Connectors must be in the STOPPED state before their offsets can be modified\"}")));
        assertFalse(ConnectClient.emRebalance(resposta(500, "{\"error_code\":500,\"message\":\"NullPointerException\"}")));
    }
}
