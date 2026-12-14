package br.gov.mt.pjc.debeziumlab.features.wal.resources;

import br.gov.mt.pjc.debeziumlab.features.wal.dtos.EstadoWalDto;
import br.gov.mt.pjc.debeziumlab.features.wal.dtos.LeituraWalDto;
import br.gov.mt.pjc.debeziumlab.features.wal.services.WalService;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/wal")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "WAL", description = "Módulo 2: WAL, LSN, slots e decodificação lógica com test_decoding")
public class WalResource {

    @Inject
    WalService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "wal_level, LSN atual, segmento e WAL retido por slot")
    public ResultadoDto<EstadoWalDto> estado() {
        return registro.resultado(service.estado());
    }

    @POST
    @Path("/espiao")
    @Operation(summary = "Cria o slot lab_espiar com o plugin test_decoding")
    public ResultadoDto<SlotDto> criar() {
        return registro.resultado(service.criarEspiao());
    }

    @POST
    @Path("/espiao/espiar")
    @Operation(summary = "pg_logical_slot_peek_changes: lê sem consumir")
    public ResultadoDto<LeituraWalDto> espiar() {
        return registro.resultado(service.espiar());
    }

    @POST
    @Path("/espiao/consumir")
    @Operation(summary = "pg_logical_slot_get_changes: lê e consome (o slot avança)")
    public ResultadoDto<LeituraWalDto> consumir() {
        return registro.resultado(service.consumir());
    }

    @DELETE
    @Path("/espiao")
    @Operation(summary = "pg_drop_replication_slot('lab_espiar')")
    public ResultadoDto<RemocaoDto> remover() {
        return registro.resultado(service.removerEspiao());
    }
}
