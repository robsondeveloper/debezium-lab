package br.gov.mt.pjc.debeziumlab.features.snapshot.services;

import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.AnaliseTopicoDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.ContagemTabelaDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.DivergenciaDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.EstadoSnapshotDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.ModoSnapshotDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.SinalDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.SinalSnapshotDto;
import br.gov.mt.pjc.debeziumlab.features.snapshot.dtos.SinalSnapshotRequestDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EnvelopeDebezium;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

import static br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils.literal;

/** Módulo 5: snapshot inicial (op=r), modos de snapshot e snapshot incremental disparado por sinal. */
@ApplicationScoped
public class SnapshotService {

    public static final int ALTERACOES_DURANTE = 10;
    public static final int LIMITE_DIVERGENCIAS = 10;

    /** Os modos do Debezium 3.7 para o PostgreSQL. */
    public static final List<ModoSnapshotDto> MODOS = List.of(
            new ModoSnapshotDto("initial", "Foto das tabelas na primeira subida (op=r), depois streaming. O padrão"),
            new ModoSnapshotDto("always", "Foto das tabelas a cada início do conector, depois streaming"),
            new ModoSnapshotDto("initial_only", "Só a foto inicial; o conector para depois dela"),
            new ModoSnapshotDto("no_data", "Sem foto: só as mudanças a partir de agora (antes chamado never)"),
            new ModoSnapshotDto("when_needed", "Foto só quando não há offset ou quando o slot perdeu a posição"),
            new ModoSnapshotDto("configuration_based", "Decide pelas propriedades snapshot.mode.configuration.based.*"),
            new ModoSnapshotDto("custom", "Implementação própria da interface Snapshotter"));

    /** Colunas comparadas entre o banco e o último evento de cada chave. */
    private static final Map<String, List<String>> COLUNAS = Map.of(
            Lab.PRODUTOS, List.of("sku", "nome", "preco", "estoque"),
            Lab.CLIENTES, List.of("nome", "email", "cidade"));

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    @Inject
    ConnectClient connect;

    @Inject
    LeitorTopicos leitor;

    public EstadoSnapshotDto estado() {
        JsonNode config = connect.getOuNulo("/connectors/" + Lab.CONECTOR_LOJA + "/config");
        String modo = config == null ? null : JsonUtils.texto(config, "snapshot.mode");
        return sql.comConexao(sessao -> {
            List<SinalDto> sinais = sessao.sql("SELECT id, type, data FROM " + Lab.SINAIS + " LIMIT 100").linhas().stream()
                    .map(l -> new SinalDto((String) l.get("id"), (String) l.get("type"), (String) l.get("data"))).toList();
            List<ContagemTabelaDto> tabelas = new ArrayList<>();
            for (String tabela : List.of(Lab.PRODUTOS, Lab.CLIENTES)) {
                tabelas.add(new ContagemTabelaDto(tabela, sessao.sql("SELECT count(*) FROM " + tabela).numero()));
            }
            return new EstadoSnapshotDto(modo == null && config != null ? "initial" : modo, MODOS, sinais, tabelas);
        });
    }

    /** INSERT do sinal execute-snapshot na tabela de sinais (o conector lê pelo próprio WAL). */
    public SinalSnapshotDto incremental(SinalSnapshotRequestDto pedido) {
        String id = "sinal-" + UUID.randomUUID().toString().substring(0, 6);
        String dados = "{\"data-collections\":[\"" + pedido.tabela() + "\"],\"type\":\"incremental\"}";
        return sql.comConexao(sessao -> {
            String lsn = consultas.lsnAtual(sessao).texto();
            sessao.sql("INSERT INTO " + Lab.SINAIS + " (id, type, data) VALUES (" + literal(id) + ", 'execute-snapshot', " + literal(dados) + ")");
            int alteracoes = 0;
            if (pedido.alterarDurante()) {
                String coluna = Lab.PRODUTOS.equals(pedido.tabela()) ? "estoque = estoque + 1" : "cidade = cidade";
                List<Object> ids = sessao.sql("SELECT id FROM " + pedido.tabela() + " ORDER BY random() LIMIT " + ALTERACOES_DURANTE)
                        .linhas().stream().map(l -> l.get("id")).toList();
                for (Object linha : ids) {
                    sessao.sql("UPDATE " + pedido.tabela() + " SET " + coluna + " WHERE id = " + linha);
                    alteracoes++;
                }
            }
            return new SinalSnapshotDto(id, pedido.tabela(), alteracoes, lsn);
        });
    }

    /** Lê o tópico inteiro e compara o último estado de cada chave com o banco. */
    public AnaliseTopicoDto analisar(String tabela) {
        String topico = "lab." + tabela;
        List<ConsumerRecord<String, String>> registros = leitor.lerTudo(topico);
        Map<String, Integer> porOp = new TreeMap<>();
        Map<String, Map<String, Object>> ultimos = new HashMap<>();
        int incrementais = 0;
        for (ConsumerRecord<String, String> registro : registros) {
            EventoCdcDto evento = EnvelopeDebezium.converter(registro.topic(), registro.partition(), registro.offset(), registro.timestamp(),
                    registro.key(), registro.value(), Map.of());
            if (evento.op() == null) {
                continue;
            }
            porOp.merge(evento.op(), 1, Integer::sum);
            if ("r".equals(evento.op()) && evento.source() != null && "incremental".equals(evento.source().snapshot())) {
                incrementais++;
            }
            if ("d".equals(evento.op())) {
                ultimos.remove(evento.idChave());
            } else if (evento.after() != null) {
                ultimos.put(evento.idChave(), evento.after());
            }
        }
        List<String> colunas = COLUNAS.get(tabela);
        List<Map<String, Object>> linhas = sql.consultar("SELECT id, " + String.join(", ", colunas) + " FROM " + tabela + " ORDER BY id").linhas();
        List<DivergenciaDto> divergencias = new ArrayList<>();
        int contadas = 0;
        for (Map<String, Object> linha : linhas) {
            String chave = String.valueOf(linha.get("id"));
            Map<String, Object> evento = ultimos.get(chave);
            boolean igual = evento != null && colunas.stream().allMatch(c -> Objects.equals(String.valueOf(linha.get(c)), String.valueOf(evento.get(c))));
            if (!igual) {
                contadas++;
                if (divergencias.size() < LIMITE_DIVERGENCIAS) {
                    divergencias.add(new DivergenciaDto(chave, new LinkedHashMap<>(linha), evento));
                }
            }
        }
        boolean consistente = contadas == 0 && ultimos.size() == linhas.size();
        return new AnaliseTopicoDto(topico, tabela, registros.size(), porOp, incrementais, ultimos.size(), linhas.size(), divergencias, consistente);
    }
}
