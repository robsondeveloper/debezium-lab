package br.gov.mt.pjc.debeziumlab.features.conectores;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class ConectoresResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void detalheExplicaAConfigEMascaraASenha() {
        given().get("/v1/conectores").then().statusCode(200)
                .body("dados.nome", hasItems("lab-loja", "lab-outbox", "lab-transformado"))
                .body("dados.find { it.nome == 'lab-loja' }.slot", equalTo("lab_loja"));
        given().get("/v1/conectores/lab-loja").then().statusCode(200)
                .body("dados.config.find { it.chave == 'database.password' }.valor", equalTo("lab_••••"))
                .body("dados.config.find { it.chave == 'plugin.name' }.valor", equalTo("pgoutput"))
                .body("dados.config.find { it.chave == 'slot.name' }.explicacao", containsString("replicação"))
                .body("dados.topicos", hasItem("lab.loja.clientes"))
                .body("chamadas.cli", everyItem(not(containsString("lab_cdc_senha"))));
    }

    @Test
    void pausarRetomarEOffsets() {
        given().put("/v1/conectores/lab-transformado/pausar").then().statusCode(200).body("dados.estado", equalTo("PAUSED"));
        given().put("/v1/conectores/lab-transformado/retomar").then().statusCode(200).body("dados.estado", equalTo("RUNNING"));
        // O Connect grava offsets a cada offset.flush.interval.ms (10 s): logo depois de um Recriar ainda não há nenhum
        LabTeste.aguardar("o primeiro offset do lab-loja", Duration.ofSeconds(40),
                () -> given().get("/v1/conectores/lab-loja/offsets").jsonPath().get("dados.lsnNumero"), lsn -> lsn != null);
        given().get("/v1/conectores/lab-loja/offsets").then().statusCode(200)
                .body("dados.slot", equalTo("lab_loja"))
                .body("dados.lsnNumero", greaterThan(0))
                .body("dados.slotConfirmado", matchesPattern("[0-9A-F]+/[0-9A-F]+"));
        // Apagar offsets exige o conector parado: o Connect responde 400, o backend 409 com a dica
        given().delete("/v1/conectores/lab-loja/offsets").then().statusCode(409).body("mensagem", containsString("stop"));
    }

    @Test
    void conectorInexistenteOuNomeInvalido() {
        given().get("/v1/conectores/lab-nao-existe").then().statusCode(404).body("mensagem", containsString("Preparar"));
        given().get("/v1/conectores/Outro_Nome").then().statusCode(400);
    }
}
