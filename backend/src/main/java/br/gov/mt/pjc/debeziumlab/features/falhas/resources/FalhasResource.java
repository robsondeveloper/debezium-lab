package br.gov.mt.pjc.debeziumlab.features.falhas.resources;

import br.gov.mt.pjc.debeziumlab.features.falhas.dtos.ConferenciaDto;
import br.gov.mt.pjc.debeziumlab.features.falhas.dtos.EstadoFalhasDto;
import br.gov.mt.pjc.debeziumlab.features.falhas.services.FalhasService;
import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/falhas")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Falhas", description = "Módulo 10: WAL retido com o Connect parado, retomada e duplicatas (at-least-once)")
public class FalhasResource {

    @Inject
    FalhasService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Slots com WAL retido, conectores (ou Connect fora), heartbeat e max_slot_wal_keep_size")
    public ResultadoDto<EstadoFalhasDto> estado() {
        return registro.resultado(service.estado());
    }

    @GET
    @Path("/conferencia")
    @Operation(summary = "Eventos com source.lsn no intervalo, únicos e repetidos")
    public ResultadoDto<ConferenciaDto> conferencia(
            @QueryParam("topico") @NotBlank(message = "Informe o tópico") @Pattern(regexp = Padroes.TOPICO_CDC, message = Padroes.MENSAGEM_TOPICO_CDC) String topico,
            @QueryParam("lsnInicial") @NotNull(message = "Informe lsnInicial") @PositiveOrZero(message = "LSN não pode ser negativo") Long lsnInicial,
            @QueryParam("lsnFinal") @NotNull(message = "Informe lsnFinal") @PositiveOrZero(message = "LSN não pode ser negativo") Long lsnFinal) {
        return registro.resultado(service.conferir(topico, lsnInicial, lsnFinal));
    }
}
