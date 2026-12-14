package br.gov.mt.pjc.debeziumlab.features.sistema.services;

import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConectoresService;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConfigsConectores;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PassoPreparacaoDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.enums.SituacaoPassoEnum;
import br.gov.mt.pjc.debeziumlab.shared.cdc.ConsumidorCdc;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.http.Requisicao;
import br.gov.mt.pjc.debeziumlab.shared.kafka.KafkaLab;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.postgres.SessaoSql;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.JsonNode;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Prepara o lab de forma idempotente (rodar de novo dá JA_EXISTIA) e o recria do zero. Só mexe no que é do lab:
 * publications {@code lab_*} (menos a {@code lab_server_pub} do Debezium Server), slots {@code lab_*} (nunca o
 * {@code lab_server}), conectores {@code lab-*} e tópicos {@code lab.*} / {@code lab-transformado.*}.
 */
@ApplicationScoped
public class PreparacaoService {

    /** Publications do lab e as tabelas de cada uma (o lab_admin cria; o lab_cdc só lê). */
    public static final Map<String, List<String>> PUBLICATIONS = publications();

    @Inject
    ExecutorSql sql;

    @Inject
    ConnectClient connect;

    @Inject
    ConfigsConectores configs;

    @Inject
    ConectoresService conectores;

    @Inject
    KafkaLab kafka;

    @Inject
    LeitorTopicos leitor;

    @Inject
    ConsumidorCdc consumidor;

    public synchronized PreparacaoDto preparar() {
        List<PassoPreparacaoDto> passos = new ArrayList<>();
        sql.comConexao(sessao -> {
            walLevel(sessao, passos);
            for (Map.Entry<String, List<String>> pub : PUBLICATIONS.entrySet()) {
                publication(sessao, pub.getKey(), pub.getValue(), passos);
            }
            identidade(sessao, "clientes", "f", "FULL", passos);
            identidade(sessao, "produtos", "d", "DEFAULT", passos);
            return null;
        });
        conector(Lab.CONECTOR_LOJA, "slot lab_loja, tópicos lab.loja.*", passos);
        conector(Lab.CONECTOR_OUTBOX, "slot lab_outbox, EventRouter → lab.outbox.pedido", passos);
        conector(Lab.CONECTOR_TRANSFORMADO, "slot lab_transformado, SMTs → lab-transformado.clientes", passos);
        return new PreparacaoDto(passos);
    }

    /**
     * Recria do zero: para cada conector do lab, PUT stop + DELETE offsets (KIP-875: apagar o conector NÃO apaga os
     * offsets, e um conector novo com o mesmo nome continuaria de onde o antigo parou, sem snapshot) + DELETE; depois
     * slots, publications, coluna telefone, tópicos e sinais; por fim o preparar.
     */
    public synchronized PreparacaoDto recriar() {
        List<PassoPreparacaoDto> passos = new ArrayList<>();
        JsonNode existentes = connect.get("/connectors");
        for (String nome : JsonUtils.textos(existentes)) {
            if (nome.startsWith(Lab.PREFIXO_CONECTOR)) {
                connect.executar(Requisicao.put("/connectors/" + nome + "/stop"));
                conectores.aguardarEstado(nome, "STOPPED");
                connect.executar(Requisicao.delete("/connectors/" + nome + "/offsets").aceitar(400, 404));
                connect.apagar("/connectors/" + nome);
                passos.add(new PassoPreparacaoDto("Conector " + nome + " parado, offsets apagados e conector removido",
                        SituacaoPassoEnum.ATUALIZADO.name()));
            }
        }
        sql.comConexao(sessao -> {
            aguardarSlotsInativos(sessao);
            TabelaDto slots = sessao.sql("SELECT slot_name FROM pg_replication_slots WHERE slot_name LIKE 'lab\\_%' AND slot_name <> "
                    + SqlUtils.literal(Lab.SLOT_SERVER) + " ORDER BY slot_name");
            for (Map<String, Object> linha : slots.linhas()) {
                String slot = (String) linha.get("slot_name");
                sessao.sql("SELECT pg_drop_replication_slot(" + SqlUtils.literal(slot) + ")");
                passos.add(new PassoPreparacaoDto("Slot " + slot + " removido (o WAL retido por ele é liberado)", SituacaoPassoEnum.ATUALIZADO.name()));
            }
            TabelaDto pubs = sessao.sql("SELECT pubname FROM pg_publication WHERE pubname LIKE 'lab\\_%' AND pubname <> "
                    + SqlUtils.literal(Lab.PUB_SERVER) + " ORDER BY pubname");
            for (Map<String, Object> linha : pubs.linhas()) {
                String pub = (String) linha.get("pubname");
                sessao.sql("DROP PUBLICATION " + SqlUtils.identificador(pub));
                passos.add(new PassoPreparacaoDto("Publication " + pub + " removida", SituacaoPassoEnum.ATUALIZADO.name()));
            }
            long telefone = sessao.sql("SELECT count(*) FROM information_schema.columns WHERE table_schema = 'loja' "
                    + "AND table_name = 'clientes' AND column_name = 'telefone'").numero();
            if (telefone > 0) {
                sessao.sql("ALTER TABLE loja.clientes DROP COLUMN telefone");
                passos.add(new PassoPreparacaoDto("Coluna telefone (módulo 8) removida de loja.clientes", SituacaoPassoEnum.ATUALIZADO.name()));
            }
            TabelaDto sinais = sessao.sql("DELETE FROM loja.debezium_signal");
            passos.add(new PassoPreparacaoDto("Tabela de sinais esvaziada (" + sinais.linhasAfetadas() + " linhas)", SituacaoPassoEnum.ATUALIZADO.name()));
            return null;
        });
        consumidor.limpar();
        int apagados = kafka.apagarTopicos(todosTopicos(), kafka.destinoRequisicao());
                consumidor.limpar();
        passos.add(new PassoPreparacaoDto("Tópicos de CDC apagados (" + apagados + ")", SituacaoPassoEnum.ATUALIZADO.name()));
        passos.addAll(preparar().passos());
        return new PreparacaoDto(passos);
    }

    // ------------------------------------------------------------------ passos

    private static void walLevel(SessaoSql sessao, List<PassoPreparacaoDto> passos) {
        String nivel = sessao.sql("SHOW wal_level").texto();
        if (!"logical".equals(nivel)) {
            throw new IllegalStateException("wal_level = " + nivel + ": a decodificação lógica exige wal_level = logical. Ajuste "
                    + "postgres/postgresql.conf e rode docker compose restart postgres (wal_level só muda com restart).");
        }
        passos.add(new PassoPreparacaoDto("wal_level = logical (decodificação lógica habilitada)", SituacaoPassoEnum.JA_EXISTIA.name()));
    }

    private static void publication(SessaoSql sessao, String nome, List<String> tabelas, List<PassoPreparacaoDto> passos) throws SQLException {
        String descricao = "Publication " + nome + " (" + String.join(", ", tabelas) + ")";
        long existe = sessao.sql("SELECT count(*) FROM pg_publication WHERE pubname = " + SqlUtils.literal(nome)).numero();
        if (existe == 0) {
            sessao.sql("CREATE PUBLICATION " + nome + " FOR TABLE " + String.join(", ", tabelas));
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.CRIADO.name()));
            return;
        }
        Set<String> atuais = sessao.sql("SELECT schemaname || '.' || tablename AS tabela FROM pg_publication_tables WHERE pubname = "
                        + SqlUtils.literal(nome)).linhas().stream().map(l -> (String) l.get("tabela"))
                .collect(Collectors.toCollection(TreeSet::new));
        if (atuais.equals(new TreeSet<>(tabelas))) {
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.JA_EXISTIA.name()));
        } else {
            sessao.sql("ALTER PUBLICATION " + nome + " SET TABLE " + String.join(", ", tabelas));
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.ATUALIZADO.name()));
        }
    }

    private static void identidade(SessaoSql sessao, String tabela, String codigo, String modo, List<PassoPreparacaoDto> passos) {
        String descricao = "REPLICA IDENTITY " + modo + " em loja." + tabela;
        String atual = sessao.sql("SELECT relreplident::text FROM pg_class WHERE oid = " + SqlUtils.literal("loja." + tabela) + "::regclass").texto();
        if (codigo.equals(atual)) {
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.JA_EXISTIA.name()));
        } else {
            sessao.sql("ALTER TABLE loja." + tabela + " REPLICA IDENTITY " + modo);
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.ATUALIZADO.name()));
        }
    }

    /** Registra (PUT config) ou reconcilia: ATUALIZADO quando a config no Connect difere da do lab. */
    private void conector(String nome, String detalhe, List<PassoPreparacaoDto> passos) {
        String descricao = "Conector " + nome + " (" + detalhe + ")";
        Map<String, String> desejada = configs.config(nome, false, true);
        JsonNode atual = connect.getOuNulo("/connectors/" + nome + "/config");
        if (atual == null) {
            connect.enviar("PUT", "/connectors/" + nome + "/config", desejada);
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.CRIADO.name()));
            return;
        }
        Map<String, String> existente = new LinkedHashMap<>();
        JsonUtils.paraMapa(atual).forEach((chave, valor) -> existente.put(chave, String.valueOf(valor)));
        existente.remove("name");
        if (existente.equals(desejada)) {
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.JA_EXISTIA.name()));
        } else {
            connect.enviar("PUT", "/connectors/" + nome + "/config", desejada);
            passos.add(new PassoPreparacaoDto(descricao, SituacaoPassoEnum.ATUALIZADO.name()));
        }
    }

    /** Depois do DELETE do conector a tarefa demora um pouco a soltar o slot (DROP de slot ativo dá erro 55006). */
    private static void aguardarSlotsInativos(SessaoSql sessao) {
        String consulta = "SELECT count(*) FROM pg_replication_slots WHERE active AND slot_name LIKE 'lab\\_%' AND slot_name <> "
                + SqlUtils.literal(Lab.SLOT_SERVER);
        long limite = System.nanoTime() + 20_000_000_000L;
        SessaoSql silenciosa = new SessaoSql(sessao.executor(), sessao.conexao(), sessao.usuario(), false, chamada -> {
        });
        while (System.nanoTime() < limite && silenciosa.sql(consulta).numero() > 0) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        sessao.sql(consulta);
    }

    private Set<String> todosTopicos() {
        // Só os que existem (ListOffsets ignora os inexistentes): os de CDC e o de heartbeat do lab-loja
        Set<String> nomes = new TreeSet<>(leitor.topicosCdc());
        nomes.add(Lab.TOPICO_HEARTBEAT);
        return new TreeSet<>(leitor.mensagens(nomes).keySet());
    }

    private static Map<String, List<String>> publications() {
        Map<String, List<String>> mapa = new LinkedHashMap<>();
        List<String> loja = new ArrayList<>(Lab.TABELAS_LOJA);
        loja.add(Lab.SINAIS);
        mapa.put(Lab.PUB_LOJA, List.copyOf(loja));
        mapa.put(Lab.PUB_OUTBOX, List.of(Lab.OUTBOX));
        mapa.put(Lab.PUB_TRANSFORMADO, List.of(Lab.CLIENTES));
        return java.util.Collections.unmodifiableMap(mapa);
    }
}
