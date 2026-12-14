package br.gov.mt.pjc.debeziumlab.features.conectores.services;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.CampoConfigDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.DetalheConectorDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.OffsetsConectorDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.TarefaConectorDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.enums.AcaoConectorEnum;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EnvelopeDebezium;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.http.Requisicao;
import br.gov.mt.pjc.debeziumlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Conectores pela API REST do Kafka Connect: listar, detalhar, pausar/retomar/parar/reiniciar e offsets (KIP-875). */
@ApplicationScoped
public class ConectoresService {

    @Inject
    ConnectClient connect;

    @Inject
    ConfigsConectores configs;

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    /** GET /connectors?expand=status&expand=info */
    public List<ConectorResumoDto> listar() {
        return resumos(connect.get("/connectors?expand=status&expand=info"));
    }

    public static List<ConectorResumoDto> resumos(JsonNode expandido) {
        List<ConectorResumoDto> lista = new ArrayList<>();
        if (expandido != null && expandido.isObject()) {
            new TreeMap<>(JsonUtils.paraMapa(expandido)).keySet().forEach(nome ->
                    lista.add(resumo(nome, expandido.get(nome).path("info").path("config"), expandido.get(nome).path("status"))));
        }
        return lista;
    }

    public static ConectorResumoDto resumo(String nome, JsonNode config, JsonNode status) {
        List<TarefaConectorDto> tarefas = new ArrayList<>();
        for (JsonNode tarefa : status.path("tasks").values()) {
            tarefas.add(new TarefaConectorDto(tarefa.path("id").asInt(), JsonUtils.texto(tarefa, "state"),
                    MascaraUtils.truncar(JsonUtils.texto(tarefa, "trace"), 1500)));
        }
        return new ConectorResumoDto(nome, JsonUtils.texto(status.path("connector"), "state"), tarefas,
                JsonUtils.texto(status, "type") != null ? JsonUtils.texto(status, "type") : "source",
                JsonUtils.texto(config, "slot.name"), JsonUtils.texto(config, "topic.prefix"));
    }

    /** Status de um conector (GET /connectors/{nome}/status + config). */
    public ConectorResumoDto status(String nome) {
        JsonNode config = existente(nome);
        return resumo(nome, config, connect.get("/connectors/" + nome + "/status"));
    }

    public DetalheConectorDto detalhar(String nome) {
        JsonNode config = existente(nome);
        JsonNode status = connect.get("/connectors/" + nome + "/status");
        JsonNode topicos = connect.get("/connectors/" + nome + "/topics");
        List<CampoConfigDto> campos = new ArrayList<>();
        // Ordem da config do lab primeiro (a do Connect vem embaralhada); o resto em ordem alfabética
        Map<String, String> desejada = configs.config(nome, false, true);
        Map<String, Object> atual = new TreeMap<>(JsonUtils.paraMapa(config));
        atual.remove("name");
        List<String> ordem = new ArrayList<>();
        if (desejada != null) {
            desejada.keySet().stream().filter(atual::containsKey).forEach(ordem::add);
        }
        atual.keySet().stream().filter(k -> !ordem.contains(k)).forEach(ordem::add);
        for (String chave : ordem) {
            String valor = String.valueOf(atual.get(chave));
            campos.add(new CampoConfigDto(chave, MascaraUtils.sensivel(chave) ? MascaraUtils.mascarar(valor) : valor,
                    explicacao(chave)));
        }
        List<String> nomesTopicos = JsonUtils.textos(topicos.path(nome).path("topics")).stream().sorted().toList();
        return new DetalheConectorDto(resumo(nome, config, status), campos, nomesTopicos);
    }

    /** PUT /connectors/{nome}/pause|resume|stop e espera (até 5 s) o novo estado. */
    public ConectorResumoDto agir(String nome, AcaoConectorEnum acao) {
        existente(nome);
        connect.executar(Requisicao.put("/connectors/" + nome + "/" + acao.getCaminho()));
        return aguardarEstado(nome, acao.getEstadoEsperado());
    }

    /** POST /connectors/{nome}/restart?includeTasks=true&onlyFailed=false */
    public ConectorResumoDto reiniciar(String nome) {
        existente(nome);
        connect.executar(Requisicao.post("/connectors/" + nome + "/restart?includeTasks=true&onlyFailed=false").aceitar(202, 204));
        return aguardarEstado(nome, "RUNNING");
    }

    /** Reaplica a config do lab (PUT /connectors/{nome}/config). */
    public DetalheConectorDto restaurar(String nome) {
        Map<String, String> desejada = configs.config(nome, false, true);
        if (desejada == null) {
            throw new IllegalArgumentException("Só os conectores do lab podem ser restaurados: " + String.join(", ", Lab.CONECTORES));
        }
        connect.enviar("PUT", "/connectors/" + nome + "/config", desejada);
        aguardarEstado(nome, "RUNNING");
        return detalhar(nome);
    }

    /** GET /connectors/{nome}/offsets e o confirmed_flush_lsn do slot. */
    public OffsetsConectorDto offsets(String nome) {
        JsonNode config = existente(nome);
        JsonNode resposta = connect.get("/connectors/" + nome + "/offsets");
        List<Map<String, Object>> offsets = new ArrayList<>();
        Long lsn = null;
        for (JsonNode item : resposta.path("offsets").values()) {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("particao", JsonUtils.paraJava(item.path("partition")));
            linha.put("offset", JsonUtils.paraJava(item.path("offset")));
            offsets.add(linha);
            Long valor = JsonUtils.numeroOuNulo(item.path("offset"), "lsn");
            if (valor != null) {
                lsn = valor;
            }
        }
        String slot = JsonUtils.texto(config, "slot.name");
        String confirmado = null;
        if (slot != null) {
            List<SlotDto> slots = sql.comConexao(consultas::slots);
            confirmado = slots.stream().filter(s -> s.nome().equals(slot)).map(SlotDto::confirmadoLsn).findFirst().orElse(null);
        }
        return new OffsetsConectorDto(offsets, EnvelopeDebezium.lsnTexto(lsn), lsn, slot, confirmado);
    }

    /** DELETE /connectors/{nome}/offsets (exige STOPPED; senão o Connect responde 400 e o backend 409). */
    public RemocaoDto apagarOffsets(String nome) {
        existente(nome);
        RespostaHttp resposta = connect.executar(Requisicao.delete("/connectors/" + nome + "/offsets"));
        return new RemocaoDto(nome + " (offsets)", resposta.sucesso());
    }

    /** Espera o conector chegar ao estado (consulta silenciosa a cada 300 ms, até 5 s) e devolve o status final visível. */
    public ConectorResumoDto aguardarEstado(String nome, String estado) {
        long limite = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < limite) {
            JsonNode status = connect.silencioso("/connectors/" + nome + "/status");
            if (status != null && estado.equals(JsonUtils.texto(status.path("connector"), "state"))
                    && status.path("tasks").values().stream().allMatch(t -> estado.equals(JsonUtils.texto(t, "state")))) {
                break;
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return status(nome);
    }

    /** Config atual (GET /connectors/{nome}/config); 404 com dica se não existir. */
    public JsonNode existente(String nome) {
        JsonNode config = connect.getOuNulo("/connectors/" + nome + "/config");
        if (config == null) {
            throw new NaoEncontradoException("O conector " + nome + " não existe no Kafka Connect. Use Preparar dados na tela Início "
                    + "para registrar os conectores do lab.");
        }
        return config;
    }

    private static String explicacao(String chave) {
        String direta = ConfigsConectores.EXPLICACOES.get(chave);
        if (direta != null) {
            return direta;
        }
        if (chave.startsWith("transforms.outbox.")) {
            return "Opção do EventRouter (SMT do padrão outbox)";
        }
        if (chave.startsWith("transforms.") || chave.startsWith("predicates")) {
            return "Opção de uma SMT (transformação por registro)";
        }
        return null;
    }
}
