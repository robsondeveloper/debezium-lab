package br.gov.mt.pjc.debeziumlab.core.exceptions;

import br.gov.mt.pjc.debeziumlab.features.console.services.ConsoleBloqueadoException;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectRecusadoException;
import br.gov.mt.pjc.debeziumlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.debeziumlab.shared.kafka.KafkaIndisponivelException;
import br.gov.mt.pjc.debeziumlab.shared.kafka.KafkaRecusadoException;
import br.gov.mt.pjc.debeziumlab.shared.kafka.TempoEsgotadoException;
import br.gov.mt.pjc.debeziumlab.shared.postgres.BancoIndisponivelException;
import br.gov.mt.pjc.debeziumlab.shared.postgres.PostgresException;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import br.gov.mt.pjc.debeziumlab.shared.valkey.ValkeyIndisponivelException;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.List;

/**
 * Converte exceções num corpo JSON simples: {@code {"status", "mensagem", "chamadas"}}. As chamadas feitas até o
 * erro vão junto, para o terminal mostrar exatamente qual SQL, requisição ao Connect ou operação do Kafka falhou.
 *
 * <p>Erros de Bean Validation continuam com o formato padrão do Quarkus (status 400 + violations).
 */
public class ManipuladorExcecoes {

    private static final Logger LOG = Logger.getLogger(ManipuladorExcecoes.class);

    @Inject
    RegistroChamadas registro;

    @ServerExceptionMapper
    public Response mapear(WebApplicationException excecao) {
        int status = excecao.getResponse().getStatus();
        String mensagem = excecao.getMessage();
        for (Throwable causa = excecao.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof tools.jackson.core.JacksonException jackson) {
                return responder(400, "JSON inválido no corpo da requisição: " + jackson.getOriginalMessage());
            }
        }
        if (mensagem == null || mensagem.startsWith("HTTP " + status) || mensagem.startsWith("Unable to find matching")) {
            mensagem = switch (status) {
                case 404 -> "Endpoint não encontrado: confira o caminho em docs/API.md ou no Swagger (/q/swagger-ui).";
                case 405 -> "Método HTTP não permitido neste endpoint: confira docs/API.md.";
                case 406 -> "Formato de resposta não suportado: este endpoint responde JSON.";
                case 415 -> "Envie o corpo como JSON (Content-Type: application/json).";
                default -> "Requisição inválida (HTTP " + status + ").";
            };
        }
        return responder(status, mensagem);
    }

    /** O Postgres recusou o SQL: o SQLSTATE decide o status (23505 → 409, 42xxx → 400...). */
    @ServerExceptionMapper
    public Response mapear(PostgresException excecao) {
        return responder(excecao.statusHttp(), excecao.getMessage() + (excecao.getSqlState() == null ? "" : " (SQLSTATE " + excecao.getSqlState() + ")"));
    }

    @ServerExceptionMapper
    public Response mapear(BancoIndisponivelException excecao) {
        LOG.warn(excecao.getMessage());
        return responder(503, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(ConnectRecusadoException excecao) {
        return responder(excecao.statusHttp(), excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(DependenciaIndisponivelException excecao) {
        LOG.warn(excecao.getMessage());
        return responder(excecao.isTimeout() ? 504 : 503, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(KafkaRecusadoException excecao) {
        if (excecao.getStatusHttp() == 502) {
            LOG.errorf(excecao, "Erro inesperado do Kafka em %s %s", excecao.getOperacao(), excecao.getCaminho());
        }
        return responder(excecao.getStatusHttp(), excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(KafkaIndisponivelException excecao) {
        LOG.warn(excecao.getMessage());
        return responder(503, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(TempoEsgotadoException excecao) {
        return responder(504, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(ValkeyIndisponivelException excecao) {
        return responder(503, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(NaoEncontradoException excecao) {
        return responder(404, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(ConsoleBloqueadoException excecao) {
        return responder(403, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(tools.jackson.core.JacksonException excecao) {
        return responder(400, "JSON inválido no corpo da requisição: " + excecao.getOriginalMessage());
    }

    @ServerExceptionMapper
    public Response mapear(IllegalArgumentException excecao) {
        return responder(400, excecao.getMessage());
    }

    @ServerExceptionMapper
    public Response mapear(IllegalStateException excecao) {
        return responder(409, excecao.getMessage());
    }

    private Response responder(int status, String mensagem) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErroDto(status, mensagem, chamadas()))
                .build();
    }

    private List<ChamadaDto> chamadas() {
        return RegistroChamadas.ativo() ? registro.chamadas() : List.of();
    }
}
