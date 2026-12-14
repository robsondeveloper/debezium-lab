package br.gov.mt.pjc.debeziumlab.features.server.services;

import br.gov.mt.pjc.debeziumlab.features.server.dtos.CheckDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.ComparacaoServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.EntradaStreamDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.EstadoServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.OffsetServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.SaudeServerDto;
import br.gov.mt.pjc.debeziumlab.features.server.dtos.StreamDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.ConsumidorCdc;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.debeziumlab.shared.http.ServerClient;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import br.gov.mt.pjc.debeziumlab.shared.valkey.ValkeyInstrumentado;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

/** Módulo 9: o Debezium Server (sem Kafka) gravando streams no Valkey, comparado com o caminho do Kafka Connect. */
@ApplicationScoped
public class ServerService {

    @ConfigProperty(name = "lab.espera-evento")
    Duration espera;

    @Inject
    ServerClient server;

    @Inject
    ValkeyInstrumentado valkey;

    @Inject
    ExecutorSql sql;

    @Inject
    ConsumidorCdc consumidor;

    @Inject
    RegistroChamadas registro;

    public EstadoServerDto estado() {
        RespostaHttp resposta = server.saude(false);
        SaudeServerDto saude;
        if (resposta == null || resposta.getJson() == null) {
            saude = new SaudeServerDto("INDISPONIVEL", List.of());
        } else {
            List<CheckDto> checks = new ArrayList<>();
            for (JsonNode check : resposta.getJson().path("checks").values()) {
                checks.add(new CheckDto(JsonUtils.texto(check, "name"), JsonUtils.texto(check, "status")));
            }
            saude = new SaudeServerDto("UP".equals(JsonUtils.texto(resposta.getJson(), "status")) ? "UP" : "DOWN", checks);
        }
        List<StreamDto> streams = new ArrayList<>();
        for (String chave : chaves()) {
            Map<String, Object> info = ValkeyInstrumentado.mapa(valkey.executar("XINFO STREAM", chave));
            streams.add(new StreamDto(chave, numero(info.get("length")), idDe(info.get("first-entry")), idDe(info.get("last-entry")),
                    numero(info.get("groups"))));
        }
        List<OffsetServerDto> offsets = new ArrayList<>();
        ValkeyInstrumentado.mapa(valkey.executar("HGETALL", Lab.CHAVE_OFFSETS_SERVER))
                .forEach((campo, valor) -> offsets.add(new OffsetServerDto(campo, String.valueOf(valor))));
        return new EstadoServerDto(saude, streams, offsets);
    }

    /** XREVRANGE chave + - COUNT n (mais novas primeiro). */
    public List<EntradaStreamDto> entradas(String chave, int quantidade) {
        return converter(valkey.executar("XREVRANGE", chave, "+", "-", "COUNT", String.valueOf(quantidade)));
    }

    /** UPDATE no produto e espera o evento no Kafka (lab.loja.produtos) e no Valkey (lab-server.loja.produtos). */
    public ComparacaoServerDto comparar(Integer produtoId) {
        int id = produtoId != null ? produtoId : sortear();
        String chave = String.valueOf(id);
        CompletableFuture<EventoCdcDto> kafka = consumidor.esperar(Lab.TOPICO_PRODUTOS,
                e -> "u".equals(e.op()) && chave.equals(e.idChave()), espera);
        String ultimoAntes = ultimoId();
        List<Map<String, Object>> linhas = sql.consultar("UPDATE loja.produtos SET estoque = estoque + 1 WHERE id = " + id + " RETURNING id").linhas();
        if (linhas.isEmpty()) {
            kafka.complete(null);
            throw new NaoEncontradoException("O produto " + id + " não existe em loja.produtos.");
        }
        EntradaStreamDto entrada = aguardarValkey(chave, ultimoAntes);
        EventoCdcDto evento = kafka.join();
        if (evento != null && evento.chamada() != null) {
            registro.registrar(evento.chamada());
        }
        return new ComparacaoServerDto(id, evento, entrada, evento == null ? 0 : evento.bytes(), entrada == null ? 0 : entrada.bytes());
    }

    /** Sonda o stream em silêncio a cada 200 ms; quando a entrada chega, repete a leitura visível (XRANGE id id). */
    private EntradaStreamDto aguardarValkey(String chave, String depoisDe) {
        long limite = System.nanoTime() + espera.toNanos();
        String inicio = depoisDe == null ? "-" : "(" + depoisDe;
        while (System.nanoTime() < limite) {
            for (EntradaStreamDto entrada : converter(valkey.silencioso("XRANGE", Lab.STREAM_PRODUTOS, inicio, "+", "COUNT", "100"))) {
                if (entrada.chave() != null && chave.equals(idDaChave(entrada.chave())) && "u".equals(entrada.op())) {
                    return converter(valkey.executar("XRANGE", Lab.STREAM_PRODUTOS, entrada.id(), entrada.id())).getFirst();
                }
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private String ultimoId() {
        List<EntradaStreamDto> ultimas = converter(valkey.silencioso("XREVRANGE", Lab.STREAM_PRODUTOS, "+", "-", "COUNT", "1"));
        return ultimas.isEmpty() ? null : ultimas.getFirst().id();
    }

    private List<String> chaves() {
        Object resposta = valkey.executar("SCAN 0 MATCH " + Lab.PREFIXO_STREAM + "* TYPE stream COUNT 1000");
        TreeSet<String> chaves = new TreeSet<>();
        if (resposta instanceof List<?> lista && lista.size() == 2 && lista.get(1) instanceof List<?> itens) {
            itens.forEach(item -> chaves.add(String.valueOf(item)));
        }
        return List.copyOf(chaves);
    }

    /** [[id, [campo, valor, ...]], ...] → entradas. */
    static List<EntradaStreamDto> converter(Object resposta) {
        List<EntradaStreamDto> entradas = new ArrayList<>();
        if (!(resposta instanceof List<?> lista)) {
            return entradas;
        }
        for (Object item : lista) {
            if (item instanceof List<?> par && par.size() == 2) {
                entradas.add(entrada(String.valueOf(par.get(0)), ValkeyInstrumentado.mapa(par.get(1))));
            }
        }
        return entradas;
    }

    static EntradaStreamDto entrada(String id, Map<String, Object> campos) {
        String valor = campos.get("value") == null ? null : String.valueOf(campos.get("value"));
        String op = null;
        if (valor != null) {
            try {
                JsonNode no = JsonUtils.de(valor);
                op = JsonUtils.texto(no.has("payload") ? no.get("payload") : no, "op");
            } catch (RuntimeException e) {
                op = null;
            }
        }
        long ms = Long.parseLong(id.split("-")[0]);
        return new EntradaStreamDto(id, Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toOffsetDateTime().toString(),
                campos.get("key") == null ? null : String.valueOf(campos.get("key")), valor, op,
                valor == null ? 0 : valor.getBytes(StandardCharsets.UTF_8).length, List.copyOf(campos.keySet()));
    }

    private static String idDaChave(String chave) {
        try {
            JsonNode no = JsonUtils.de(chave);
            JsonNode payload = no.has("payload") ? no.get("payload") : no;
            return payload.has("id") ? payload.get("id").asString() : chave;
        } catch (RuntimeException e) {
            return chave;
        }
    }

    private static String idDe(Object entrada) {
        return entrada instanceof List<?> par && !par.isEmpty() ? String.valueOf(par.get(0)) : null;
    }

    private static long numero(Object valor) {
        return valor instanceof Number n ? n.longValue() : valor == null ? 0 : Long.parseLong(String.valueOf(valor));
    }

    private int sortear() {
        List<Map<String, Object>> linhas = sql.consultar("SELECT id FROM loja.produtos ORDER BY random() LIMIT 1").linhas();
        if (linhas.isEmpty()) {
            throw new NaoEncontradoException("loja.produtos está vazia.");
        }
        return ((Number) linhas.getFirst().get("id")).intValue();
    }
}
