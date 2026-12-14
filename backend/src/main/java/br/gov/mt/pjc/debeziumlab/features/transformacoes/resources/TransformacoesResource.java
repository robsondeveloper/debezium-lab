package br.gov.mt.pjc.debeziumlab.features.transformacoes.resources;

import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.ComparacaoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.ComparacaoSmtDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.EstadoTransformacaoDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.TransformacaoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.services.TransformacoesService;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/transformacoes")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Transformações", description = "Módulo 6: SMTs (unwrap, filtro, rota, máscara) no conector lab-transformado")
public class TransformacoesResource {

    @Inject
    TransformacoesService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Estado do lab-transformado e a cadeia de SMTs")
    public ResultadoDto<EstadoTransformacaoDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Liga/desliga a máscara do e-mail e o schema no JSON (PUT /connectors/lab-transformado/config)")
    public ResultadoDto<EstadoTransformacaoDto> alterar(@Valid @NotNull(message = "Envie mascararEmail e schemasJson") TransformacaoRequestDto pedido) {
        return registro.resultado(service.alterar(pedido));
    }

    @POST
    @Path("/comparar")
    @Operation(summary = "UPDATE num cliente e o evento nos dois tópicos (envelope x transformado)")
    public ResultadoDto<ComparacaoSmtDto> comparar(@Valid ComparacaoRequestDto pedido) {
        return registro.resultado(service.comparar(pedido == null ? null : pedido.clienteId()));
    }
}
