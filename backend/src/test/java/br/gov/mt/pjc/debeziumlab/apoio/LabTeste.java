package br.gov.mt.pjc.debeziumlab.apoio;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static io.restassured.RestAssured.given;

/**
 * Apoio dos testes de integração. Eles falam com o Postgres, o Kafka Connect, o Kafka e o Valkey de verdade: no host,
 * pelas portas publicadas (25436, 28083, 29095, 36379); no compose (-Dquarkus.test.profile=compose, na rede do
 * compose), pelos nomes dos serviços, e aí o Debezium Server também é alcançável.
 */
public final class LabTeste {

    private LabTeste() {
    }

    /** Rodando na rede do compose (o Debezium Server só é alcançável lá). */
    public static boolean noCompose() {
        return "compose".equals(System.getProperty("quarkus.test.profile"));
    }

    /** Espera lab-loja, lab-outbox e lab-transformado RUNNING; roda o preparar se faltar algo. */
    public static void aguardarLabPronto() {
        aguardar("os conectores do lab ficarem RUNNING", Duration.ofSeconds(120), () -> {
            JsonPath conectores = given().get("/v1/conectores").jsonPath();
            List<String> rodando = conectores.getList("dados.findAll { it.estado == 'RUNNING' }.nome");
            if (rodando == null || !rodando.containsAll(List.of("lab-loja", "lab-outbox", "lab-transformado"))) {
                given().contentType(ContentType.JSON).post("/v1/sistema/preparar");
            }
            return rodando;
        }, r -> r != null && r.containsAll(List.of("lab-loja", "lab-outbox", "lab-transformado")));
    }

    public static String sufixo() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    /** INSERT de um cliente com e-mail único; devolve o id. */
    public static int inserirCliente(String nome) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("nome", nome, "email", "teste-" + sufixo() + "@exemplo.com.br", "cidade", "Cuiabá"))
                .post("/v1/eventos/clientes").then().statusCode(200).extract().path("dados.id");
    }

    public static <T> T aguardar(String oQue, Duration limite, Supplier<T> leitura, Predicate<T> pronto) {
        long fim = System.nanoTime() + limite.toNanos();
        T valor = leitura.get();
        while (!pronto.test(valor)) {
            if (System.nanoTime() > fim) {
                throw new AssertionError("Tempo esgotado esperando " + oQue + " (último valor: " + valor + ")");
            }
            dormir(500);
            valor = leitura.get();
        }
        return valor;
    }

    public static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
