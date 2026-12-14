package br.gov.mt.pjc.debeziumlab.features.conectores.resources;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.DetalheConectorDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.OffsetsConectorDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.enums.AcaoConectorEnum;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConectoresService;
import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

@Path("/conectores")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Conectores", description = "Módulo 3: ciclo de vida dos conectores pela API REST do Kafka Connect e offsets (KIP-875)")
public class ConectoresResource {

    @Inject
    ConectoresService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Conectores com estado e tarefas (curl -s 'http://localhost:28083/connectors?expand=status&expand=info')")
    public ResultadoDto<List<ConectorResumoDto>> listar() {
        return registro.resultado(service.listar());
    }

    @GET
    @Path("/{nome}")
    @Operation(summary = "Config explicada campo a campo, status e tópicos (curl -s http://localhost:28083/connectors/lab-loja)")
    public ResultadoDto<DetalheConectorDto> detalhar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.detalhar(nome));
    }

    @PUT
    @Path("/{nome}/pausar")
    @Operation(summary = "Pausar as tarefas (curl -s -X PUT http://localhost:28083/connectors/lab-loja/pause)")
    public ResultadoDto<ConectorResumoDto> pausar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.agir(nome, AcaoConectorEnum.PAUSAR));
    }

    @PUT
    @Path("/{nome}/retomar")
    @Operation(summary = "Retomar (curl -s -X PUT http://localhost:28083/connectors/lab-loja/resume)")
    public ResultadoDto<ConectorResumoDto> retomar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.agir(nome, AcaoConectorEnum.RETOMAR));
    }

    @PUT
    @Path("/{nome}/parar")
    @Operation(summary = "Parar mantendo config e offsets (curl -s -X PUT http://localhost:28083/connectors/lab-loja/stop)")
    public ResultadoDto<ConectorResumoDto> parar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.agir(nome, AcaoConectorEnum.PARAR));
    }

    @POST
    @Path("/{nome}/reiniciar")
    @Operation(summary = "Reiniciar conector e tarefas (curl -s -X POST 'http://localhost:28083/connectors/lab-loja/restart?includeTasks=true')")
    public ResultadoDto<ConectorResumoDto> reiniciar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.reiniciar(nome));
    }

    @POST
    @Path("/{nome}/restaurar")
    @Operation(summary = "Reaplicar a config do lab (curl -s -X PUT http://localhost:28083/connectors/lab-loja/config -d '...')")
    public ResultadoDto<DetalheConectorDto> restaurar(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.restaurar(nome));
    }

    @GET
    @Path("/{nome}/offsets")
    @Operation(summary = "Offset guardado pelo Connect e LSN confirmado no slot (curl -s http://localhost:28083/connectors/lab-loja/offsets)")
    public ResultadoDto<OffsetsConectorDto> offsets(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.offsets(nome));
    }

    @DELETE
    @Path("/{nome}/offsets")
    @Operation(summary = "Apagar os offsets de um conector parado (curl -s -X DELETE http://localhost:28083/connectors/lab-loja/offsets)")
    public ResultadoDto<RemocaoDto> apagarOffsets(@PathParam("nome") @Pattern(regexp = Padroes.CONECTOR, message = Padroes.MENSAGEM_CONECTOR) String nome) {
        return registro.resultado(service.apagarOffsets(nome));
    }
}
