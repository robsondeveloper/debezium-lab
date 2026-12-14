package br.gov.mt.pjc.debeziumlab.features.eventos;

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
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class EventosResourceTest {

    private static final Duration ESPERA = Duration.ofSeconds(30);

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    @Test
    void insertUpdateEDeleteChegamPeloSse() {
        try (SseTeste sse = new SseTeste("lab.loja.clientes")) {
            int id = LabTeste.inserirCliente("Cliente SSE");
            JsonPath criado = sse.aguardar("op=c do cliente " + id, e -> "c".equals(e.getString("op")) && e.getInt("chave.id") == id, ESPERA);
            assertNull(criado.get("before"));
            assertEquals("Cliente SSE", criado.getString("after.nome"));
            assertEquals("ENVELOPE", criado.getString("formato"));
            assertTrue(criado.getBoolean("schemas"));
            assertEquals("lab", criado.getString("source.conector"));
            assertEquals("clientes", criado.getString("source.tabela"));
            assertEquals("false", criado.getString("source.snapshot"));
            assertEquals("EVENTO", criado.getString("chamada.metodo"));

            // clientes tem REPLICA IDENTITY FULL: o before vem completo
            given().contentType(ContentType.JSON).body(Map.of("nome", "Cliente SSE 2", "email", "sse-" + LabTeste.sufixo() + "@exemplo.com.br", "cidade", "Sinop"))
                    .put("/v1/eventos/clientes/" + id).then().statusCode(200);
            JsonPath alterado = sse.aguardar("op=u do cliente " + id, e -> "u".equals(e.getString("op")) && e.getInt("chave.id") == id, ESPERA);
            assertEquals("Cliente SSE", alterado.getString("before.nome"));
            assertEquals("Cuiabá", alterado.getString("before.cidade"));
            assertEquals("Sinop", alterado.getString("after.cidade"));

            given().delete("/v1/eventos/clientes/" + id).then().statusCode(200).body("dados.removido", equalTo(true));
            JsonPath apagado = sse.aguardar("op=d do cliente " + id, e -> "d".equals(e.getString("op")) && e.getInt("chave.id") == id, ESPERA);
            assertNull(apagado.get("after"));
            sse.aguardar("tombstone do cliente " + id, e -> "TOMBSTONE".equals(e.getString("formato")) && e.getInt("chave.id") == id, ESPERA);
        }
    }

    @Test
    void produtoComReplicaIdentityDefaultNaoTrazBefore() {
        try (SseTeste sse = new SseTeste("lab.loja.produtos")) {
            given().contentType(ContentType.JSON).body(Map.of("nome", "Caneca de teste", "preco", "41.90", "estoque", 12))
                    .put("/v1/eventos/produtos/7").then().statusCode(200).body("dados.preco", equalTo("41.90"));
            JsonPath evento = sse.aguardar("op=u do produto 7", e -> "u".equals(e.getString("op")) && e.getInt("chave.id") == 7, ESPERA);
            assertNull(evento.get("before"));
            assertEquals("41.90", evento.getString("after.preco"));
        }
        given().get("/v1/eventos/identidade").then().body("dados.find { it.tabela == 'produtos' }.modo", equalTo("DEFAULT"));
    }

    @Test
    void validacaoEConflitos() {
        given().contentType(ContentType.JSON).body(Map.of("sku", "errado", "nome", "X", "preco", "1.999", "estoque", -1))
                .post("/v1/eventos/produtos").then().statusCode(400);
        given().contentType(ContentType.JSON).body(Map.of("nome", "Duplicado", "email", "ana.souza@exemplo.com.br", "cidade", "Cuiabá"))
                .post("/v1/eventos/clientes").then().statusCode(409).body("mensagem", containsString("23505"));
        given().contentType(ContentType.JSON).body(Map.of("nome", "X", "email", "x-" + LabTeste.sufixo() + "@exemplo.com.br", "cidade", "Y"))
                .put("/v1/eventos/clientes/999999").then().statusCode(404);
        given().get("/v1/eventos/recentes?topico=outro").then().statusCode(400);
        given().contentType(ContentType.JSON).body(Map.of("modo", "FULL")).put("/v1/eventos/identidade/pg_class").then().statusCode(400);
    }

    @Test
    void topicosERecentes() {
        given().get("/v1/eventos/topicos").then().statusCode(200)
                .body("dados.find { it.nome == 'lab.loja.produtos' }.mensagens", greaterThanOrEqualTo(50))
                .body("dados.find { it.nome == 'lab.loja.produtos' }.origem", equalTo("conector lab-loja"));
        given().get("/v1/eventos/recentes?topico=lab.loja.produtos&quantidade=5").then().statusCode(200)
                .body("dados.size()", lessThanOrEqualTo(5))
                .body("chamadas", empty());
    }
}
