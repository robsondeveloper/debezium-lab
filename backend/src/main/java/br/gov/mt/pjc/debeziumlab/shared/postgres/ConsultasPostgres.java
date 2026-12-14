package br.gov.mt.pjc.debeziumlab.shared.postgres;

import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Map;

/** Consultas ao catálogo usadas por vários módulos: slots, LSN atual, WAL retido. */
@ApplicationScoped
public class ConsultasPostgres {

    public static final String SQL_SLOTS = """
            SELECT slot_name, plugin, active, active_pid, restart_lsn::text AS restart_lsn,
                   confirmed_flush_lsn::text AS confirmed_flush_lsn, wal_status,
                   COALESCE(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn), 0)::bigint AS wal_retido_bytes
            FROM pg_replication_slots
            ORDER BY slot_name""";

    public static final String SQL_LSN = "SELECT pg_current_wal_lsn()::text AS lsn, (pg_current_wal_lsn() - '0/0'::pg_lsn)::bigint AS numero";

    /** LSN atual em texto e em número. */
    public record Lsn(String texto, long numero) {
    }

    public List<SlotDto> slots(SessaoSql sessao) {
        return slots(sessao.sql(SQL_SLOTS));
    }

    public static List<SlotDto> slots(TabelaDto tabela) {
        return tabela.linhas().stream().map(ConsultasPostgres::slot).toList();
    }

    public Lsn lsnAtual(SessaoSql sessao) {
        Map<String, Object> linha = sessao.sql(SQL_LSN).primeira();
        return new Lsn((String) linha.get("lsn"), ((Number) linha.get("numero")).longValue());
    }

    private static SlotDto slot(Map<String, Object> linha) {
        String nome = (String) linha.get("slot_name");
        long retido = linha.get("wal_retido_bytes") instanceof Number n ? n.longValue() : 0L;
        Object pid = linha.get("active_pid");
        return new SlotDto(nome, (String) linha.get("plugin"), Boolean.TRUE.equals(linha.get("active")),
                pid instanceof Number n ? n.intValue() : null, (String) linha.get("restart_lsn"), (String) linha.get("confirmed_flush_lsn"),
                retido, bytesLegiveis(retido), (String) linha.get("wal_status"), Lab.donoSlot(nome));
    }

    /** 1536 → "1,5 kB"; 16777216 → "16 MB" (base 1024, como o pg_size_pretty). */
    public static String bytesLegiveis(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        String[] unidades = {"kB", "MB", "GB", "TB"};
        double valor = bytes;
        int i = -1;
        while (valor >= 1024 && i < unidades.length - 1) {
            valor /= 1024;
            i++;
        }
        String numero = valor >= 10 || valor == Math.floor(valor) ? String.valueOf(Math.round(valor))
                : String.format(java.util.Locale.ROOT, "%.1f", valor).replace('.', ',');
        return numero + " " + unidades[i];
    }
}
