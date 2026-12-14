package br.gov.mt.pjc.debeziumlab.features.schema;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import br.gov.mt.pjc.debeziumlab.apoio.SseTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class SchemaResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
        if (Boolean.TRUE.equals(given().get("/v1/schema").path("dados.temTelefone"))) {
            alterar("REMOVER_TELEFONE");
        }
    }

    @AfterEach
    void limpar() {
        if (Boolean.TRUE.equals(given().get("/v1/schema").path("dados.temTelefone"))) {
            alterar("REMOVER_TELEFONE");
        }
    }

    private static io.restassured.response.ValidatableResponse alterar(String acao) {
        return given().contentType(ContentType.JSON).body(Map.of("acao", acao)).post("/v1/schema/alteracoes").then();
    }

    @Test
    void colunaNovaApareceNoProximoEventoSemEventoDeDdl() {
        alterar("ADICIONAR_TELEFONE").statusCode(200).body("dados.temTelefone", equalTo(true));
        alterar("ADICIONAR_TELEFONE").statusCode(409);
        try (SseTeste sse = new SseTeste("lab.loja.clientes")) {
            int id = given().contentType(ContentType.JSON).post("/v1/schema/clientes").then().statusCode(200)
                    .body("dados.telefone", startsWith("(65)")).extract().path("dados.id");
            JsonPath evento = sse.aguardar("op=c com telefone", e -> "c".equals(e.getString("op")) && e.getInt("chave.id") == id, Duration.ofSeconds(30));
            assertTrue(evento.getString("after.telefone").startsWith("(65)"));
        }
        alterar("ALTERAR_TIPO_TELEFONE").statusCode(200)
                .body("dados.colunas.find { it.nome == 'telefone' }.tipo", equalTo("character varying(20)"));
        given().get("/v1/schema/ddl").then().statusCode(200).body("dados.eventosDdl", equalTo(0)).body("dados.explicacao", containsString("DDL"));
        alterar("REMOVER_TELEFONE").statusCode(200).body("dados.temTelefone", equalTo(false));
        alterar("REMOVER_TELEFONE").statusCode(409);
    }
}
