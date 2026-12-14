package br.gov.mt.pjc.debeziumlab.features.server;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class ServerResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void streamsEOffsetsDoDebeziumServer() {
        given().get("/v1/server").then().statusCode(200)
                .body("dados.saude.estado", equalTo(LabTeste.noCompose() ? "UP" : "INDISPONIVEL"))
                .body("dados.streams.chave", hasItems("lab-server.loja.clientes", "lab-server.loja.produtos"))
                .body("dados.streams.find { it.chave == 'lab-server.loja.produtos' }.tamanho", greaterThanOrEqualTo(50))
                .body("dados.offsets[0].campo", containsString("lab-server"))
                .body("chamadas.metodo", hasItems("SCAN", "XINFO STREAM", "HGETALL"));
        given().get("/v1/server/streams/lab-server.loja.produtos?quantidade=2").then().statusCode(200)
                .body("dados.size()", equalTo(2))
                .body("dados[0].campos", hasItems("key", "value"));
        given().get("/v1/server/streams/outra-chave").then().statusCode(400);
    }

    @Test
    void eventoChegaNoKafkaENoValkey() {
        given().contentType(ContentType.JSON).body(Map.of("produtoId", 9)).post("/v1/server/comparar").then().statusCode(200)
                .body("dados.kafka.op", equalTo("u"))
                .body("dados.valkey.op", equalTo("u"))
                .body("dados.valkey.chave", containsString("9"))
                .body("dados.bytesValkey", greaterThan(0))
                .body("dados.bytesKafka", greaterThan(0));
    }
}
