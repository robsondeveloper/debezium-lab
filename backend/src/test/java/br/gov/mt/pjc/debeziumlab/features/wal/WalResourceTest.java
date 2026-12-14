package br.gov.mt.pjc.debeziumlab.features.wal;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

@QuarkusTest
class WalResourceTest {

    @AfterEach
    void limpar() {
        given().delete("/v1/wal/espiao");
    }

    @Test
    void peekNaoConsomeEGetConsome() {
        given().delete("/v1/wal/espiao");
        given().get("/v1/wal").then().statusCode(200).body("dados.walLevel", equalTo("logical")).body("dados.espiaoExiste", equalTo(false));
        given().post("/v1/wal/espiao").then().statusCode(200).body("dados.nome", equalTo("lab_espiar")).body("dados.plugin", equalTo("test_decoding"));
        given().post("/v1/wal/espiao").then().statusCode(409);

        int id = LabTeste.inserirCliente("Cliente WAL");
        JsonPath peek = given().post("/v1/wal/espiao/espiar").then().statusCode(200)
                .body("dados.modo", equalTo("PEEK"))
                .body("dados.mudancas.dados", hasItem(allOf(containsString("table loja.clientes: INSERT"), containsString("id[integer]:" + id))))
                .extract().jsonPath();
        assertEquals(peek.getString("dados.confirmadoAntes"), peek.getString("dados.confirmadoDepois"));
        // Espiar de novo devolve as mesmas mudanças
        given().post("/v1/wal/espiao/espiar").then().body("dados.mudancas.size()", equalTo(peek.getList("dados.mudancas").size()));

        JsonPath consumo = given().post("/v1/wal/espiao/consumir").then().statusCode(200).body("dados.modo", equalTo("GET")).extract().jsonPath();
        assertNotEquals(consumo.getString("dados.confirmadoAntes"), consumo.getString("dados.confirmadoDepois"));
        given().post("/v1/wal/espiao/espiar").then().body("dados.mudancas", empty());

        given().delete("/v1/wal/espiao").then().statusCode(200).body("dados.removido", equalTo(true));
        given().delete("/v1/wal/espiao").then().statusCode(200).body("dados.removido", equalTo(false));
        given().post("/v1/wal/espiao/espiar").then().statusCode(404);
    }

    @Test
    void loteMostraOIntervaloDeLsn() {
        JsonPath lote = given().contentType(ContentType.JSON).body(Map.of("operacao", "ALTERAR_PRODUTOS", "quantidade", 3))
                .post("/v1/eventos/lote").then().statusCode(200).body("dados.ids.size()", equalTo(3)).extract().jsonPath();
        assert lote.getLong("dados.lsnFinalNumero") > lote.getLong("dados.lsnInicialNumero");
    }
}
