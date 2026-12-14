package br.gov.mt.pjc.debeziumlab.features.sistema.destrutivo;

import br.gov.mt.pjc.debeziumlab.apoio.LabTeste;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/**
 * Teste destrutivo (fora da execução padrão): exige o Kafka Connect PARADO antes de rodar (o backend não controla
 * containers).
 *
 * <pre>
 * docker compose stop connect
 * ... mvn -B test -Dquarkus.test.profile=compose -Dgrupos.excluidos=nenhum -Dtest=ConnectParadoTest
 * docker compose start connect
 * </pre>
 */
@QuarkusTest
@Tag("destrutivo")
class ConnectParadoTest {

    @Test
    void comOConnectParadoOSlotRetemOWal() {
        given().get("/v1/sistema/saude").then().statusCode(200)
                .body("dados.estado", equalTo("DEGRADADO"))
                .body("dados.detalhe", containsString("Kafka Connect fora do ar"));
        given().get("/v1/conectores").then().statusCode(503).body("mensagem", containsString("docker compose"));
        long antes = ((Number) given().get("/v1/falhas").then().statusCode(200)
                .body("dados.connectDisponivel", equalTo(false))
                .body("dados.slots.find { it.nome == 'lab_loja' }.ativo", equalTo(false))
                .extract().path("dados.slots.find { it.nome == 'lab_loja' }.walRetidoBytes")).longValue();
        // O banco continua aceitando escrita; o slot inativo segura o WAL que o conector ainda não leu
        given().contentType(ContentType.JSON).body(Map.of("operacao", "ALTERAR_PRODUTOS", "quantidade", 20))
                .post("/v1/eventos/lote").then().statusCode(200);
        LabTeste.aguardar("o WAL retido crescer", Duration.ofSeconds(10),
                () -> ((Number) given().get("/v1/falhas").path("dados.slots.find { it.nome == 'lab_loja' }.walRetidoBytes")).longValue(),
                depois -> depois > antes);
    }
}
