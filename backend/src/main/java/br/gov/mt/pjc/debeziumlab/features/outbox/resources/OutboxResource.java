package br.gov.mt.pjc.debeziumlab.features.outbox.resources;

import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.EstadoOutboxDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.PedidoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.ResultadoPedidoDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.services.OutboxService;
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

@Path("/outbox")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Outbox", description = "Módulo 7: dual write x padrão outbox com o EventRouter")
public class OutboxResource {

    @Inject
    OutboxService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Pedidos, linhas da outbox e a conciliação com o tópico lab.outbox.pedido")
    public ResultadoDto<EstadoOutboxDto> estado() {
        return registro.resultado(service.estado());
    }

    @POST
    @Path("/pedidos")
    @Operation(summary = "Cria um pedido em modo DUAL_WRITE ou OUTBOX (com falha simulada ou rollback)")
    public ResultadoDto<ResultadoPedidoDto> criar(@Valid @NotNull(message = "Envie o modo do pedido") PedidoRequestDto pedido) {
        return registro.resultado(service.criar(pedido));
    }
}
