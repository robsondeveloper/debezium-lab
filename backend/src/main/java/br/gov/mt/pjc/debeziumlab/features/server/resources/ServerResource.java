package br.gov.mt.pjc.debeziumlab.features.server.resources;

import br.gov.mt.pjc.debeziumlab.features.server.dtos.ComparacaoServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.ComparacaoServerRequestDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.EntradaStreamDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.EstadoServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.services.ServerService;
import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

@Path("/server")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Debezium Server", description = "Módulo 9: Debezium Server gravando streams no Valkey, sem Kafka")
public class ServerResource {

    @Inject
    ServerService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Saúde do servidor, streams (XINFO STREAM) e offsets (HGETALL metadata:debezium:offsets)")
    public ResultadoDto<EstadoServerDto> estado() {
        return registro.resultado(service.estado());
    }

    @GET
    @Path("/streams/{chave}")
    @Operation(summary = "XREVRANGE <chave> + - COUNT n")
    public ResultadoDto<List<EntradaStreamDto>> entradas(
            @PathParam("chave") @Pattern(regexp = Padroes.STREAM, message = Padroes.MENSAGEM_STREAM) String chave,
            @QueryParam("quantidade") @DefaultValue("10") @Min(value = 1, message = "Quantidade mínima: 1") @Max(value = 100, message = "Quantidade máxima: 100") int quantidade) {
        return registro.resultado(service.entradas(chave, quantidade));
    }

    @POST
    @Path("/comparar")
    @Operation(summary = "UPDATE num produto e o evento no Kafka e no Valkey")
    public ResultadoDto<ComparacaoServerDto> comparar(@Valid ComparacaoServerRequestDto pedido) {
        return registro.resultado(service.comparar(pedido == null ? null : pedido.produtoId()));
    }
}
