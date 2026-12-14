package br.gov.mt.pjc.debeziumlab.shared.http;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Cliente da API REST do Kafka Connect. Os services passam o caminho ({@code /connectors/lab-loja/status}); o cliente
 * completa a URL, monta a CLI equivalente ({@code curl -s http://localhost:28083/...}, com a senha do banco mascarada)
 * e delega ao {@link HttpInstrumentado}, que registra a chamada.
 */
@ApplicationScoped
public class ConnectClient {

    public static final String SERVICO = "Kafka Connect";

    @ConfigProperty(name = "connect.url")
    String url;

    @Inject
    HttpInstrumentado http;

    @Inject
    JsonMapper json;

    public String url() {
        return url;
    }

    /** Executa e devolve a resposta; status fora de 2xx (e dos aceitos) vira {@link ConnectRecusadoException}. */
    public RespostaHttp executar(Requisicao requisicao) {
        String caminho = requisicao.getCaminho();
        String corpo = requisicao.getCorpo() == null ? null : new String(requisicao.getCorpo(), StandardCharsets.UTF_8);
        PedidoHttp.PedidoHttpBuilder pedido = PedidoHttp.builder()
                .alvo(ChamadaDto.ALVO_CONNECT)
                .metodo(requisicao.getMetodo())
                .url(url + caminho)
                .caminho(caminho)
                .identidade("anônimo")
                .cli(requisicao.getCli() != null ? requisicao.getCli()
                        : CliUtils.curlConnect(requisicao.getMetodo(), caminho, MascaraUtils.mascararTexto(corpo)))
                .corpo(requisicao.getCorpo())
                .aceitarTodos(requisicao.isAceitarTodos())
                .registrada(!requisicao.isSilenciosa())
                .timeout(requisicao.getTimeout() == null ? Duration.ofSeconds(15) : requisicao.getTimeout())
                .servico(SERVICO);
        requisicao.getAceitos().forEach(pedido::aceitar);
        requisicao.getCabecalhos().forEach(pedido::cabecalho);
        if (requisicao.getCorpo() != null) {
            pedido.cabecalho("Content-Type", requisicao.getTipoConteudo() == null ? "application/json" : requisicao.getTipoConteudo());
        }
        PedidoHttp montado = pedido.build();
        RespostaHttp resposta = http.executar(montado);
        // Logo depois de criar ou apagar conectores, o worker rebalanceia e responde 409 ("rebalance is in progress")
        // ou 500 (RebalanceNeededException). É passageiro: tenta de novo (cada tentativa aparece no terminal).
        for (int tentativa = 1; tentativa <= TENTATIVAS_REBALANCE && emRebalance(resposta) && !requisicao.isSilenciosa(); tentativa++) {
            dormir(500);
            resposta = http.executar(montado);
        }
        if (!resposta.sucesso() && !requisicao.isAceitarTodos() && !requisicao.getAceitos().contains(resposta.getStatus())) {
            throw new ConnectRecusadoException(resposta.getStatus(), "O Kafka Connect recusou " + requisicao.getMetodo() + " " + caminho
                    + " (HTTP " + resposta.getStatus() + "): " + MascaraUtils.mascararTexto(HttpInstrumentado.mensagemErro(resposta))
                    + dica(resposta.getStatus(), caminho), requisicao.getMetodo(), caminho);
        }
        return resposta;
    }

    public JsonNode get(String caminho) {
        return executar(Requisicao.get(caminho)).getJson();
    }

    /** GET que devolve {@code null} no 404 (sem erro no terminal). */
    public JsonNode getOuNulo(String caminho) {
        RespostaHttp resposta = executar(Requisicao.get(caminho).aceitar(404));
        return resposta.getStatus() == 404 ? null : resposta.getJson();
    }

    /** Envia JSON (POST/PUT). */
    public RespostaHttp enviar(String metodo, String caminho, Object corpo, int... aceitos) {
        Requisicao requisicao = Requisicao.de(metodo, caminho).aceitar(aceitos);
        if (corpo != null) {
            requisicao.texto(json.writeValueAsString(corpo), "application/json");
        }
        return executar(requisicao);
    }

    /** DELETE que aceita 404 (já não existia). */
    public RespostaHttp apagar(String caminho) {
        return executar(Requisicao.delete(caminho).aceitar(404));
    }

    /** Sondagem silenciosa (badge de saúde, espera na subida): {@code null} se não responder ou responder com erro. */
    public JsonNode silencioso(String caminho) {
        try {
            RespostaHttp resposta = executar(Requisicao.get(caminho).silenciosa().aceitarTodos().timeout(Duration.ofSeconds(3)));
            return resposta.sucesso() ? resposta.getJson() : null;
        } catch (DependenciaIndisponivelException e) {
            return null;
        }
    }

    static final int TENTATIVAS_REBALANCE = 20;

    /** 409/500 cuja mensagem fala de rebalance do grupo de workers. */
    static boolean emRebalance(RespostaHttp resposta) {
        if (resposta.getStatus() != 409 && resposta.getStatus() != 500) {
            return false;
        }
        String mensagem = HttpInstrumentado.mensagemErro(resposta);
        String minusculas = mensagem == null ? "" : mensagem.toLowerCase(java.util.Locale.ROOT);
        return minusculas.contains("rebalance") || minusculas.contains("stale configuration");
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String dica(int status, String caminho) {
        if (status == 404 && caminho.startsWith("/connectors/")) {
            return " Dica: o conector não existe; use Preparar dados na tela Início para registrar os conectores do lab.";
        }
        if (caminho.endsWith("/offsets")) {
            return " Dica: ler é livre, mas alterar ou apagar offsets exige o conector parado (PUT /connectors/<nome>/stop).";
        }
        if (status == 409) {
            return " Dica: o worker está rebalanceando (acabou de subir ou um conector mudou); tente de novo em alguns segundos.";
        }
        return "";
    }
}
