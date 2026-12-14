package br.gov.mt.pjc.debeziumlab.features.snapshot.resources;

import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.AnaliseTopicoDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.EstadoSnapshotDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.SinalSnapshotDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.SinalSnapshotRequestDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.services.SnapshotService;
import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/snapshot")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Snapshot", description = "Módulo 5: snapshot inicial, modos e snapshot incremental por sinal")
public class SnapshotResource {

    @Inject
    SnapshotService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "snapshot.mode do lab-loja, sinais e linhas por tabela")
    public ResultadoDto<EstadoSnapshotDto> estado() {
        return registro.resultado(service.estado());
    }

    @POST
    @Path("/incremental")
    @Operation(summary = "INSERT do sinal execute-snapshot (incremental) em loja.debezium_signal")
    public ResultadoDto<SinalSnapshotDto> incremental(@Valid @NotNull(message = "Envie a tabela") SinalSnapshotRequestDto pedido) {
        return registro.resultado(service.incremental(pedido));
    }

    @GET
    @Path("/analise")
    @Operation(summary = "Lê o tópico inteiro e compara o último evento de cada chave com o banco")
    public ResultadoDto<AnaliseTopicoDto> analise(
            @QueryParam("tabela") @NotBlank(message = "Informe a tabela") @Pattern(regexp = Padroes.TABELA_CDC, message = Padroes.MENSAGEM_TABELA_CDC) String tabela) {
        return registro.resultado(service.analisar(tabela));
    }
}
