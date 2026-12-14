package br.gov.mt.pjc.debeziumlab.features.console.resources;

import br.gov.mt.pjc.debeziumlab.features.console.dtos.BloqueioDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.ConnectRequestDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.RespostaConnectDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.RespostaSqlDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.SqlRequestDto;
import br.gov.mt.pjc.debeziumlab.features.console.services.ConsoleService;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

@Path("/console")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Console", description = "Módulo 11: API REST do Connect e SQL livres, com lista de bloqueio")
public class ConsoleResource {

    @Inject
    ConsoleService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Path("/bloqueios")
    @Operation(summary = "O que o console recusa, o motivo e a alternativa")
    public ResultadoDto<List<BloqueioDto>> bloqueios() {
        return registro.resultado(ConsoleService.BLOQUEIOS);
    }

    @POST
    @Path("/connect")
    @Operation(summary = "Requisição livre à API REST do Kafka Connect")
    public ResultadoDto<RespostaConnectDto> connect(@Valid @NotNull(message = "Envie método e caminho") ConnectRequestDto pedido) {
        return registro.resultado(service.connect(pedido));
    }

    @POST
    @Path("/sql")
    @Operation(summary = "SQL livre como lab_admin no banco loja (até 200 linhas)")
    public ResultadoDto<RespostaSqlDto> sql(@Valid @NotNull(message = "Envie o SQL") SqlRequestDto pedido) {
        return registro.resultado(service.sql(pedido.sql()));
    }
}
