package br.gov.mt.pjc.debeziumlab.features.console;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class ConsoleResourceTest {

    private static io.restassured.response.ValidatableResponse sql(String comando) {
        return given().contentType(ContentType.JSON).body(Map.of("sql", comando)).post("/v1/console/sql").then();
    }

    @Test
    void sqlLivreEBloqueios() {
        given().get("/v1/console/bloqueios").then().statusCode(200).body("dados.regra", hasItem("ALTER SYSTEM"));
        sql("SELECT slot_name FROM pg_replication_slots ORDER BY 1").statusCode(200)
                .body("dados.tabela.linhas.slot_name", hasItem("lab_loja"))
                .body("chamadas[0].alvo", equalTo("POSTGRES"));
        sql("SELECT 'DROP DATABASE loja' AS texto").statusCode(200);
        sql("ALTER SYSTEM SET wal_level = replica").statusCode(403).body("mensagem", containsString("postgresql.conf"));
        sql("drop   database loja").statusCode(403);
        sql("SELECT pg_drop_replication_slot('lab_server')").statusCode(403);
        sql("SELECT pg_drop_replication_slot('outro')").statusCode(403);
        sql("SELECT pg_terminate_backend(1)").statusCode(403);
        sql("COPY loja.clientes TO PROGRAM 'cat'").statusCode(403);
        sql("DROP ROLE lab_cdc").statusCode(403);
        sql("SELECT * FROM tabela_que_nao_existe").statusCode(400).body("mensagem", containsString("42P01"));
    }

    @Test
    void connectLivreEBloqueio() {
        given().contentType(ContentType.JSON).body(Map.of("metodo", "GET", "caminho", "/connectors/lab-loja/topics"))
                .post("/v1/console/connect").then().statusCode(200)
                .body("dados.status", equalTo(200)).body("dados.json", equalTo(true)).body("dados.corpo", containsString("lab.loja.clientes"));
        given().contentType(ContentType.JSON).body(Map.of("metodo", "GET", "caminho", "/connectors/lab-loja/config"))
                .post("/v1/console/connect").then().statusCode(200).body("dados.corpo", not(containsString("lab_cdc_senha")));
        given().contentType(ContentType.JSON).body(Map.of("metodo", "DELETE", "caminho", "/connectors/meu-conector"))
                .post("/v1/console/connect").then().statusCode(403);
        given().contentType(ContentType.JSON).body(Map.of("metodo", "TRACE", "caminho", "/"))
                .post("/v1/console/connect").then().statusCode(400);
    }
}
