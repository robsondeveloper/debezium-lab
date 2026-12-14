package br.gov.mt.pjc.debeziumlab.features.schema.resources;

import br.gov.mt.pjc.debeziumlab.features.schema.dtos.AlteracaoSchemaRequestDto;
import br.gov.mt.pjc.debeziumlab.features.schema.dtos.BuscaDdlDto;
import br.gov.mt.pjc.debeziumlab.features.schema.dtos.EstadoSchemaDto;
import br.gov.mt.pjc.debeziumlab.features.schema.services.SchemaService;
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

import java.util.Map;

@Path("/schema")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Schema", description = "Módulo 8: ALTER TABLE e o que muda (e o que não aparece) nos eventos")
public class SchemaResource {

    @Inject
    SchemaService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Colunas de loja.clientes e os campos do último evento")
    public ResultadoDto<EstadoSchemaDto> estado() {
        return registro.resultado(service.estado());
    }

    @POST
    @Path("/alteracoes")
    @Operation(summary = "ALTER TABLE loja.clientes (adicionar, remover ou mudar o tipo do telefone)")
    public ResultadoDto<EstadoSchemaDto> alterar(@Valid @NotNull(message = "Envie a ação") AlteracaoSchemaRequestDto pedido) {
        return registro.resultado(service.alterar(pedido.acao()));
    }

    @POST
    @Path("/clientes")
    @Operation(summary = "INSERT de um cliente de exemplo (com telefone, se a coluna existir)")
    public ResultadoDto<Map<String, Object>> inserir() {
        return registro.resultado(service.inserirCliente());
    }

    @GET
    @Path("/ddl")
    @Operation(summary = "Procura eventos de DDL nos tópicos de CDC")
    public ResultadoDto<BuscaDdlDto> ddl() {
        return registro.resultado(service.buscarDdl());
    }
}
