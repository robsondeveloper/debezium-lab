package br.gov.mt.pjc.debeziumlab.features.eventos.resources;

import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ClienteDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ClienteRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.IdentidadeDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.IdentidadeRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.LoteDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.LoteRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoAlteracaoDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.dtos.ProdutoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.eventos.services.DominioService;
import br.gov.mt.pjc.debeziumlab.features.eventos.services.EventosService;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.TopicoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import io.smallrye.mutiny.Multi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.reactive.RestStreamElementType;

import java.util.List;

@Path("/eventos")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Eventos", description = "Módulo 4: DML no Postgres e os eventos de mudança (envelope Debezium) chegando pelo SSE")
public class EventosResource {

    private static final String ID_INVALIDO = "O id deve ser um número positivo";

    @Inject
    EventosService eventos;

    @Inject
    DominioService dominio;

    @Inject
    RegistroChamadas registro;

    @GET
    @Path("/fluxo")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    @Operation(summary = "SSE com os eventos novos dos tópicos de CDC (sem topicos = todos)")
    public Multi<EventoCdcDto> fluxo(@QueryParam("topicos") @Pattern(regexp = Padroes.LISTA_TOPICOS, message = Padroes.MENSAGEM_LISTA_TOPICOS) String topicos) {
        return eventos.fluxo(topicos);
    }

    @GET
    @Path("/recentes")
    @Operation(summary = "Últimos eventos guardados de um tópico (do mais antigo para o mais novo)")
    public ResultadoDto<List<EventoCdcDto>> recentes(
            @QueryParam("topico") @NotBlank(message = "Informe o tópico") @Pattern(regexp = Padroes.TOPICO_CDC, message = Padroes.MENSAGEM_TOPICO_CDC) String topico,
            @QueryParam("quantidade") @DefaultValue("30") @Min(value = 1, message = "Quantidade mínima: 1") @Max(value = 200, message = "Quantidade máxima: 200") int quantidade) {
        return registro.resultado(eventos.recentes(topico, quantidade));
    }

    @GET
    @Path("/topicos")
    @Operation(summary = "Tópicos de CDC com a quantidade de registros (Metadata + ListOffsets)")
    public ResultadoDto<List<TopicoCdcDto>> topicos() {
        return registro.resultado(eventos.topicos());
    }

    @GET
    @Path("/clientes")
    @Operation(summary = "Últimos 20 clientes")
    public ResultadoDto<List<ClienteDto>> clientes() {
        return registro.resultado(dominio.clientes());
    }

    @POST
    @Path("/clientes")
    @Operation(summary = "INSERT em loja.clientes (gera um evento op=c)")
    public ResultadoDto<ClienteDto> inserirCliente(@Valid @NotNull(message = "Envie o cliente") ClienteRequestDto cliente) {
        return registro.resultado(dominio.inserirCliente(cliente));
    }

    @PUT
    @Path("/clientes/{id}")
    @Operation(summary = "UPDATE em loja.clientes (op=u; com REPLICA IDENTITY FULL o before vem completo)")
    public ResultadoDto<ClienteDto> alterarCliente(@PathParam("id") @Min(value = 1, message = ID_INVALIDO) int id,
                                                   @Valid @NotNull(message = "Envie o cliente") ClienteRequestDto cliente) {
        return registro.resultado(dominio.alterarCliente(id, cliente));
    }

    @DELETE
    @Path("/clientes/{id}")
    @Operation(summary = "DELETE em loja.clientes (op=d seguido de um tombstone)")
    public ResultadoDto<RemocaoDto> removerCliente(@PathParam("id") @Min(value = 1, message = ID_INVALIDO) int id) {
        return registro.resultado(dominio.removerCliente(id));
    }

    @GET
    @Path("/produtos")
    @Operation(summary = "Produtos (até 60)")
    public ResultadoDto<List<ProdutoDto>> produtos() {
        return registro.resultado(dominio.produtos());
    }

    @POST
    @Path("/produtos")
    @Operation(summary = "INSERT em loja.produtos")
    public ResultadoDto<ProdutoDto> inserirProduto(@Valid @NotNull(message = "Envie o produto") ProdutoRequestDto produto) {
        return registro.resultado(dominio.inserirProduto(produto));
    }

    @PUT
    @Path("/produtos/{id}")
    @Operation(summary = "UPDATE em loja.produtos (REPLICA IDENTITY DEFAULT: o before vem nulo)")
    public ResultadoDto<ProdutoDto> alterarProduto(@PathParam("id") @Min(value = 1, message = ID_INVALIDO) int id,
                                                   @Valid @NotNull(message = "Envie o produto") ProdutoAlteracaoDto produto) {
        return registro.resultado(dominio.alterarProduto(id, produto));
    }

    @DELETE
    @Path("/produtos/{id}")
    @Operation(summary = "DELETE em loja.produtos")
    public ResultadoDto<RemocaoDto> removerProduto(@PathParam("id") @Min(value = 1, message = ID_INVALIDO) int id) {
        return registro.resultado(dominio.removerProduto(id));
    }

    @GET
    @Path("/identidade")
    @Operation(summary = "REPLICA IDENTITY das tabelas do domínio")
    public ResultadoDto<List<IdentidadeDto>> identidades() {
        return registro.resultado(dominio.identidades());
    }

    @PUT
    @Path("/identidade/{tabela}")
    @Operation(summary = "ALTER TABLE loja.<tabela> REPLICA IDENTITY DEFAULT|FULL")
    public ResultadoDto<IdentidadeDto> alterarIdentidade(
            @PathParam("tabela") @Pattern(regexp = Padroes.TABELA_DOMINIO, message = Padroes.MENSAGEM_TABELA_DOMINIO) String tabela,
            @Valid @NotNull(message = "Envie o modo") IdentidadeRequestDto pedido) {
        return registro.resultado(dominio.alterarIdentidade(tabela, pedido.modo()));
    }

    @POST
    @Path("/lote")
    @Operation(summary = "Gera mudanças em série (uma transação por mudança) e devolve o intervalo de LSN")
    public ResultadoDto<LoteDto> lote(@Valid @NotNull(message = "Envie a operação e a quantidade") LoteRequestDto pedido) {
        return registro.resultado(dominio.lote(pedido));
    }
}
