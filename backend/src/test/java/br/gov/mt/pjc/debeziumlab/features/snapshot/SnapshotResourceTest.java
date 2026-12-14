package br.gov.mt.pjc.debeziumlab.features.snapshot;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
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
class SnapshotResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void snapshotIncrementalTerminaEOTopicoFicaConsistente() {
        given().get("/v1/snapshot").then().statusCode(200)
                .body("dados.modoConfigurado", equalTo("initial"))
                .body("dados.modos.modo", hasItems("initial", "no_data", "when_needed"))
                .body("dados.tabelas.find { it.tabela == 'loja.produtos' }.linhas", greaterThanOrEqualTo(50));
        int antes = given().get("/v1/snapshot/analise?tabela=loja.produtos").then().statusCode(200).extract().path("dados.incrementais");
        long linhas = ((Number) given().get("/v1/snapshot").path("dados.tabelas.find { it.tabela == 'loja.produtos' }.linhas")).longValue();

        given().contentType(ContentType.JSON).body(Map.of("tabela", "loja.produtos", "alterarDurante", true))
                .post("/v1/snapshot/incremental").then().statusCode(200)
                .body("dados.sinalId", startsWith("sinal-"))
                .body("dados.alteracoes", equalTo(10));

        // Terminou: todas as linhas foram relidas como op=r incremental e o último estado de cada chave bate com o banco
        JsonPath analise = LabTeste.aguardar("o snapshot incremental terminar", Duration.ofSeconds(60),
                () -> given().get("/v1/snapshot/analise?tabela=loja.produtos").jsonPath(),
                a -> a.getInt("dados.incrementais") >= antes + linhas && a.getBoolean("dados.consistente"));
        assert analise.getInt("dados.porOp.u") >= 10;
        given().get("/v1/snapshot").then().body("dados.sinais.tipo", hasItems("execute-snapshot", "snapshot-window-open", "snapshot-window-close"));
    }

    @Test
    void tabelaForaDoLab() {
        given().get("/v1/snapshot/analise?tabela=pg_catalog.pg_class").then().statusCode(400);
    }
}
