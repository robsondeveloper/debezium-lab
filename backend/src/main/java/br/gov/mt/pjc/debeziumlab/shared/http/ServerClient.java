package br.gov.mt.pjc.debeziumlab.shared.http;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;

/**
 * Health check do Debezium Server (aplicação Quarkus, só na rede interna: debezium-server:8080). Responde 200 com
 * {@code {"status":"UP"}} ou 503 com {@code "DOWN"}; os dois são respostas esperadas, não erros.
 */
@ApplicationScoped
public class ServerClient {

    public static final String SERVICO = "Debezium Server";
    public static final String HEALTH = "/q/health";

    @ConfigProperty(name = "debezium-server.url")
    String url;

    @Inject
    HttpInstrumentado http;

    /** GET /q/health; {@code null} se o servidor não responder. */
    public RespostaHttp saude(boolean silenciosa) {
        try {
            return http.executar(PedidoHttp.builder()
                    .alvo(ChamadaDto.ALVO_SERVER)
                    .metodo("GET")
                    .url(url + HEALTH)
                    .caminho(HEALTH)
                    .identidade("anônimo")
                    .cli(CliUtils.server(HEALTH))
                    .aceitarTodos(true)
                    .registrada(!silenciosa)
                    .timeout(Duration.ofSeconds(3))
                    .servico(SERVICO)
                    .build());
        } catch (DependenciaIndisponivelException e) {
            return null;
        }
    }
}
