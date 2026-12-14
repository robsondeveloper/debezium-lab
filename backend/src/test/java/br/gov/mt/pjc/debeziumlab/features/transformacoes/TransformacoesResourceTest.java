package br.gov.mt.pjc.debeziumlab.features.transformacoes;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class TransformacoesResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @AfterEach
    void restaurar() {
        given().contentType(ContentType.JSON).body(Map.of("mascararEmail", false, "schemasJson", true)).put("/v1/transformacoes");
    }

    @Test
    void smtsAchatamFiltramRenomeiamEMascaram() {
        given().get("/v1/transformacoes").then().statusCode(200)
                .body("dados.smts.nome", contains("unwrap", "semTombstone", "rota"))
                .body("dados.topicoTransformado", equalTo("lab-transformado.clientes"));

        given().contentType(ContentType.JSON).body(Map.of("clienteId", 3)).post("/v1/transformacoes/comparar").then().statusCode(200)
                .body("dados.original.formato", equalTo("ENVELOPE"))
                .body("dados.transformado.formato", equalTo("PLANO"))
                .body("dados.transformado.topico", equalTo("lab-transformado.clientes"))
                .body("dados.transformado.after.__op", equalTo("u"))
                .body("dados.bytesTransformado", lessThan(given().contentType(ContentType.JSON).body(Map.of("clienteId", 3))
                        .post("/v1/transformacoes/comparar").<Integer>path("dados.bytesOriginal")));

        given().contentType(ContentType.JSON).body(Map.of("mascararEmail", true, "schemasJson", false)).put("/v1/transformacoes").then().statusCode(200)
                .body("dados.mascararEmail", equalTo(true)).body("dados.schemasJson", equalTo(false))
                .body("dados.conector.estado", equalTo("RUNNING"));
        given().contentType(ContentType.JSON).body(Map.of("clienteId", 4)).post("/v1/transformacoes/comparar").then().statusCode(200)
                .body("dados.transformado.after.email", equalTo("************"))
                .body("dados.transformado.schemas", equalTo(false))
                .body("dados.original.after.email", containsString("@"));
    }
}
