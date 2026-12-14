package br.gov.mt.pjc.debeziumlab.features.wal.services;

import br.gov.mt.pjc.debeziumlab.features.wal.dtos.EstadoWalDto;
import br.gov.mt.pjc.debeziumlab.features.wal.dtos.LeituraWalDto;
import br.gov.mt.pjc.debeziumlab.features.wal.dtos.MudancaWalDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.postgres.SessaoSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

/** Módulo 2: decodificação lógica "na mão" com um slot test_decoding (o espião), sem Debezium no meio. */
@ApplicationScoped
public class WalService {

    public static final int LIMITE_MUDANCAS = 50;

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    public EstadoWalDto estado() {
        return sql.comConexao(sessao -> {
            String nivel = sessao.sql("SHOW wal_level").texto();
            Map<String, Object> linha = sessao.sql("SELECT pg_current_wal_lsn()::text AS lsn, (pg_current_wal_lsn() - '0/0'::pg_lsn)::bigint AS numero, "
                    + "pg_walfile_name(pg_current_wal_lsn()) AS segmento").primeira();
            List<SlotDto> slots = consultas.slots(sessao);
            return new EstadoWalDto(nivel, (String) linha.get("lsn"), ((Number) linha.get("numero")).longValue(), (String) linha.get("segmento"),
                    slots, slots.stream().anyMatch(s -> Lab.SLOT_ESPIAO.equals(s.nome())));
        });
    }

    /** pg_create_logical_replication_slot('lab_espiar', 'test_decoding'); 409 (SQLSTATE 42710) se já existir. */
    public SlotDto criarEspiao() {
        return sql.comConexao(sessao -> {
            sessao.sql("SELECT * FROM pg_create_logical_replication_slot('" + Lab.SLOT_ESPIAO + "', 'test_decoding')");
            return slot(sessao);
        });
    }

    public LeituraWalDto espiar() {
        return ler("PEEK", "pg_logical_slot_peek_changes");
    }

    public LeituraWalDto consumir() {
        return ler("GET", "pg_logical_slot_get_changes");
    }

    public RemocaoDto removerEspiao() {
        return sql.comConexao(sessao -> {
            long existe = sessao.sql("SELECT count(*) FROM pg_replication_slots WHERE slot_name = '" + Lab.SLOT_ESPIAO + "'").numero();
            if (existe == 0) {
                return new RemocaoDto(Lab.SLOT_ESPIAO, false);
            }
            sessao.sql("SELECT pg_drop_replication_slot('" + Lab.SLOT_ESPIAO + "')");
            return new RemocaoDto(Lab.SLOT_ESPIAO, true);
        });
    }

    private LeituraWalDto ler(String modo, String funcao) {
        return sql.comConexao(sessao -> {
            String antes = confirmado(sessao);
            List<MudancaWalDto> mudancas = sessao.sql("SELECT lsn::text AS lsn, xid::text::bigint AS xid, data FROM " + funcao + "('"
                    + Lab.SLOT_ESPIAO + "', NULL, " + LIMITE_MUDANCAS + ")").linhas().stream()
                    .map(l -> new MudancaWalDto((String) l.get("lsn"), l.get("xid") instanceof Number n ? n.longValue() : null, (String) l.get("data")))
                    .toList();
            return new LeituraWalDto(modo, mudancas, antes, confirmado(sessao));
        });
    }

    private static String confirmado(SessaoSql sessao) {
        List<Map<String, Object>> linhas = sessao.sql("SELECT confirmed_flush_lsn::text AS confirmado FROM pg_replication_slots WHERE slot_name = '"
                + Lab.SLOT_ESPIAO + "'").linhas();
        if (linhas.isEmpty()) {
            throw new NaoEncontradoException("O slot " + Lab.SLOT_ESPIAO + " não existe: crie o espião primeiro (POST /v1/wal/espiao).");
        }
        return (String) linhas.getFirst().get("confirmado");
    }

    private SlotDto slot(SessaoSql sessao) {
        return consultas.slots(sessao).stream().filter(s -> Lab.SLOT_ESPIAO.equals(s.nome())).findFirst().orElseThrow();
    }
}
