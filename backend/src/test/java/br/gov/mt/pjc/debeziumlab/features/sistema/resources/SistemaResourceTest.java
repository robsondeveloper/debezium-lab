package br.gov.mt.pjc.debeziumlab.features.sistema.resources;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class SistemaResourceTest {

    @BeforeEach
    void prontoParaTestar() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void deveMostrarOPipelineEAPreparacaoIdempotente() {
        given().get("/v1/sistema/saude").then().statusCode(200)
                .body("dados.estado", equalTo(LabTeste.noCompose() ? "ATIVO" : "DEGRADADO"))
                .body("dados.versao", equalTo("Debezium 3.7.1.Final"))
                .body("chamadas", empty());

        given().get("/v1/sistema/status").then().statusCode(200)
                .body("dados.versaoDebezium", equalTo("3.7.1.Final"))
                .body("dados.versaoConnect", equalTo("4.3.1"))
                .body("dados.versaoPostgres", startsWith("18."))
                .body("dados.walLevel", equalTo("logical"))
                .body("dados.componentes.nome", contains("Postgres", "Kafka Connect", "Debezium Server", "Valkey"))
                .body("dados.plugins.classe", hasItem("io.debezium.connector.postgresql.PostgresConnector"))
                .body("dados.slots.nome", hasItems("lab_loja", "lab_outbox", "lab_transformado", "lab_server"))
                .body("dados.slots.find { it.nome == 'lab_server' }.dono", equalTo("Debezium Server"))
                .body("dados.publications.find { it.nome == 'lab_loja' }.tabelas", hasItems("loja.clientes", "loja.debezium_signal"))
                .body("dados.topicos.nome", hasItems("lab.loja.clientes", "lab.loja.produtos"))
                .body("chamadas.alvo", hasItems("POSTGRES", "CONNECT", "KAFKA", "VALKEY", "SERVER"));

        // Idempotente: rodar duas vezes seguidas dá JA_EXISTIA em todos os passos
        given().contentType(ContentType.JSON).post("/v1/sistema/preparar").then().statusCode(200);
        given().contentType(ContentType.JSON).post("/v1/sistema/preparar").then().statusCode(200)
                .body("dados.passos.size()", equalTo(9))
                .body("dados.passos.situacao", everyItem(equalTo("JA_EXISTIA")));

        given().get("/v1/sistema/credenciais").then().statusCode(200)
                .body("dados.enderecos.url", hasItem("http://localhost:28083"))
                .body("dados.usuarios.usuario", contains("lab_admin", "lab_cdc"))
                .body("dados.comandos", hasItem(containsString("psql -U lab_admin -d loja")));
    }

    @Test
    void endpointInexistenteDevolveErroNoFormatoDoLab() {
        given().get("/v1/sistema/nada").then().statusCode(404).body("status", equalTo(404)).body("mensagem", containsString("docs/API.md"));
    }
}
