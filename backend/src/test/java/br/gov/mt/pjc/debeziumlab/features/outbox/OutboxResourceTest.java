package br.gov.mt.pjc.debeziumlab.features.outbox;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import br.gov.mt.pjc.debeziumlab.apoio.SseTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class OutboxResourceTest {

    @BeforeEach
    void pronto() {
        LabTeste.aguardarLabPronto();
    }

    private static JsonPath pedido(String modo, boolean falhar, boolean rollback) {
        return given().contentType(ContentType.JSON).body(Map.of("modo", modo, "falharAntesDePublicar", falhar, "rollback", rollback))
                .post("/v1/outbox/pedidos").then().statusCode(200).extract().jsonPath();
    }

    @Test
    void outboxCommitadoViraEventoPeloEventRouter() {
        try (SseTeste sse = new SseTeste("lab.outbox.pedido")) {
            JsonPath resultado = pedido("OUTBOX", true, false);
            assertEquals("VIA_CDC", resultado.getString("dados.destinoEvento"));
            String id = String.valueOf(resultado.getInt("dados.pedidoId"));
            JsonPath evento = sse.aguardar("evento do pedido " + id, e -> id.equals(e.getString("chave")), Duration.ofSeconds(30));
            assertEquals("OUTBOX", evento.getString("formato"));
            assertEquals("PedidoCriado", evento.getString("headers.tipoEvento"));
            assertEquals(Integer.parseInt(id), evento.getInt("after.pedidoId"));
        }
    }

    @Test
    void rollbackNaoGeraEvento() {
        JsonPath resultado = pedido("OUTBOX", false, true);
        assertEquals("NENHUM", resultado.getString("dados.destinoEvento"));
        assertFalse(resultado.getBoolean("dados.pedidoNoBanco"));
        int id = resultado.getInt("dados.pedidoId");
        // Um pedido commitado depois serve de marca: quando o evento dele chegar, o do rollback já teria chegado
        try (SseTeste sse = new SseTeste("lab.outbox.pedido")) {
            String marca = String.valueOf(pedido("OUTBOX", false, false).getInt("dados.pedidoId"));
            sse.aguardar("evento da marca " + marca, e -> marca.equals(e.getString("chave")), Duration.ofSeconds(30));
        }
        given().get("/v1/eventos/recentes?topico=lab.outbox.pedido&quantidade=200").then()
                .body("dados.chave", not(hasItem(String.valueOf(id))));
        List<Integer> ids = given().get("/v1/outbox").path("dados.pedidos.id");
        assertFalse(ids.contains(id));
    }

    @Test
    void dualWriteQueCaiPerdeOEvento() {
        JsonPath perdido = pedido("DUAL_WRITE", true, false);
        assertEquals("PERDIDO", perdido.getString("dados.destinoEvento"));
        JsonPath publicado = pedido("DUAL_WRITE", false, false);
        assertEquals("PUBLICADO", publicado.getString("dados.destinoEvento"));
        given().get("/v1/outbox").then().statusCode(200)
                .body("dados.pedidosSemEvento", hasItem(perdido.getInt("dados.pedidoId")))
                .body("dados.pedidosSemEvento", not(hasItem(publicado.getInt("dados.pedidoId"))))
                .body("chamadas.metodo", hasItem("Fetch"));
    }

    @Test
    void modoInvalido() {
        given().contentType(ContentType.JSON).body(Map.of("modo", "OUTRO")).post("/v1/outbox/pedidos").then().statusCode(400);
    }
}
