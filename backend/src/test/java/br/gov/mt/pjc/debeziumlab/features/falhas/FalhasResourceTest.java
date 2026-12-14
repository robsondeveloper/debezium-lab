package br.gov.mt.pjc.debeziumlab.features.falhas;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import br.gov.mt.pjc.debeziumlab.apoio.SseTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class FalhasResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void estadoEConferenciaSemDuplicatas() {
        given().get("/v1/falhas").then().statusCode(200)
                .body("dados.connectDisponivel", equalTo(true))
                .body("dados.heartbeatMs", equalTo(10000))
                .body("dados.maxSlotWalKeepSize", equalTo("-1"))
                .body("dados.slots.nome", hasItem("lab_loja"));
        JsonPath lote;
        try (SseTeste sse = new SseTeste("lab.loja.clientes")) {
            lote = given().contentType(ContentType.JSON).body(Map.of("operacao", "INSERIR_CLIENTES", "quantidade", 5))
                    .post("/v1/eventos/lote").then().statusCode(200).extract().jsonPath();
            int ultimo = lote.getInt("dados.ids[4]");
            sse.aguardar("o último cliente do lote", e -> "c".equals(e.getString("op")) && e.getInt("chave.id") == ultimo, Duration.ofSeconds(30));
        }
        given().get("/v1/falhas/conferencia?topico=lab.loja.clientes&lsnInicial=" + lote.getLong("dados.lsnInicialNumero")
                        + "&lsnFinal=" + lote.getLong("dados.lsnFinalNumero")).then().statusCode(200)
                .body("dados.eventosNoIntervalo", greaterThanOrEqualTo(5))
                .body("dados.duplicados", equalTo(0));
        given().get("/v1/falhas/conferencia?topico=lab.loja.clientes&lsnInicial=10&lsnFinal=5").then().statusCode(400);
    }
}
