package br.gov.mt.pjc.debeziumlab.features.sistema.resources;

import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.CredenciaisDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.SaudeDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.StatusDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.services.PreparacaoService;
import br.gov.mt.pjc.debeziumlab.features.sistema.services.SistemaService;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/sistema")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Sistema", description = "Módulo 1: saúde, visão do pipeline, preparar e recriar o lab")
public class SistemaResource {

    @Inject
    SistemaService sistema;

    @Inject
    PreparacaoService preparacao;

    @Inject
    RegistroChamadas registro;

    @GET
    @Path("/saude")
    @Operation(summary = "Badge de status (silencioso): Postgres, Connect, Debezium Server e Valkey")
    public ResultadoDto<SaudeDto> saude() {
        return registro.resultado(sistema.saude());
    }

    @GET
    @Path("/status")
    @Operation(summary = "Versões, componentes, plugins, conectores, slots, publications e tópicos de CDC")
    public ResultadoDto<StatusDto> status() {
        return registro.resultado(sistema.status());
    }

    @POST
    @Path("/preparar")
    @Operation(summary = "Publications, REPLICA IDENTITY e conectores do lab (idempotente)")
    public ResultadoDto<PreparacaoDto> preparar() {
        return registro.resultado(preparacao.preparar());
    }

    @POST
    @Path("/recriar")
    @Operation(summary = "Apaga conectores, offsets, slots, publications e tópicos do lab e prepara de novo")
    public ResultadoDto<PreparacaoDto> recriar() {
        return registro.resultado(preparacao.recriar());
    }

    @GET
    @Path("/credenciais")
    @Operation(summary = "Endereços, usuários do banco e comandos prontos para copiar")
    public ResultadoDto<CredenciaisDto> credenciais() {
        return registro.resultado(sistema.credenciais());
    }
}
