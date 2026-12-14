package br.gov.mt.pjc.debeziumlab.apoio;

import io.restassured.RestAssured;
import io.restassured.path.json.JsonPath;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.function.Predicate;

/** Abre o fluxo SSE de /v1/eventos/fluxo e guarda os eventos (linhas "data:"). Fechar = cancelar. */
public final class SseTeste implements AutoCloseable {

    private final List<JsonPath> eventos = new CopyOnWriteArrayList<>();
    private final CompletableFuture<HttpResponse<Void>> resposta;
    private final HttpClient cliente = HttpClient.newHttpClient();

    public SseTeste(String topicos) {
        URI uri = URI.create(RestAssured.baseURI + ":" + RestAssured.port + "/v1/eventos/fluxo?topicos=" + topicos);
        HttpRequest pedido = HttpRequest.newBuilder(uri).header("Accept", "text/event-stream").build();
        resposta = cliente.sendAsync(pedido, HttpResponse.BodyHandlers.fromLineSubscriber(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription assinatura) {
                assinatura.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(String linha) {
                if (linha.startsWith("data:")) {
                    eventos.add(new JsonPath(linha.substring(5).trim()));
                }
            }

            @Override
            public void onError(Throwable erro) {
            }

            @Override
            public void onComplete() {
            }
        }));
        LabTeste.dormir(500);
    }

    /** Espera o primeiro evento que satisfaz o filtro e o devolve. */
    public JsonPath aguardar(String oQue, Predicate<JsonPath> filtro, Duration limite) {
        return LabTeste.aguardar(oQue, limite, () -> eventos.stream().filter(filtro).findFirst().orElse(null), e -> e != null);
    }

    public List<JsonPath> eventos() {
        return eventos;
    }

    @Override
    public void close() {
        resposta.cancel(true);
        cliente.shutdownNow();
    }
}
