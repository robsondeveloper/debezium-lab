package br.gov.mt.pjc.debeziumlab.shared.cdc;

import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/**
 * Separa um registro de CDC nas partes do envelope Debezium:
 *
 * <pre>
 * {"schema": {...},            ← só com value.converter.schemas.enable=true (o padrão do Connect)
 *  "payload": {
 *    "before": {...} | null,    ← estado anterior (null no insert; só a chave sem REPLICA IDENTITY FULL)
 *    "after":  {...} | null,    ← estado novo (null no delete)
 *    "source": {"name", "lsn", "txId", "schema", "table", "snapshot", "ts_ms", ...},
 *    "op": "c" | "u" | "d" | "r" | "t" | "m",
 *    "ts_ms": 1797268194288 }}
 * </pre>
 *
 * Também entende o valor achatado pelo ExtractNewRecordState (campos {@code __op} e {@code __source_ts_ms}), o evento
 * do EventRouter (o payload da outbox) e o tombstone (valor nulo, que existe para a compactação apagar a chave).
 */
public final class EnvelopeDebezium {

    private EnvelopeDebezium() {
    }

    public static EventoCdcDto converter(String topico, int particao, long offset, long timestampMs, String chave, String valor,
                                         Map<String, String> headers) {
        String id = topico + "-" + particao + "-" + offset;
        String instante = Instant.ofEpochMilli(timestampMs).toString();
        Object chaveConvertida = chave(chave);
        if (valor == null) {
            return new EventoCdcDto(id, topico, particao, offset, instante, EventoCdcDto.TOMBSTONE, chaveConvertida, null, null, null,
                    null, null, headers, 0, false, null, null);
        }
        int bytes = valor.getBytes(StandardCharsets.UTF_8).length;
        String cru = MascaraUtils.truncar(valor);
        JsonNode raiz = ler(valor);
        if (raiz == null || !raiz.isObject()) {
            return new EventoCdcDto(id, topico, particao, offset, instante, EventoCdcDto.PLANO, chaveConvertida, null, null, null, null,
                    null, headers, bytes, false, cru, null);
        }
        boolean schemas = raiz.has("schema") && raiz.has("payload");
        JsonNode payload = schemas ? raiz.get("payload") : raiz;
        if (payload.isObject() && payload.has("op") && (payload.has("after") || payload.has("before"))) {
            return new EventoCdcDto(id, topico, particao, offset, instante, EventoCdcDto.ENVELOPE, chaveConvertida,
                    texto(payload.get("op")), objeto(payload.get("before")), objeto(payload.get("after")), fonte(payload.get("source")),
                    numero(payload.get("ts_ms")), headers, bytes, schemas, cru, null);
        }
        if (topico.startsWith("lab.outbox.")) {
            return new EventoCdcDto(id, topico, particao, offset, instante, EventoCdcDto.OUTBOX, chaveConvertida, null, null,
                    objetoOuEmbrulho(payload), null, null, headers, bytes, schemas, cru, null);
        }
        // Achatado pelo ExtractNewRecordState (add.fields=op,source.ts_ms → __op, __source_ts_ms)
        String op = payload.has("__op") ? texto(payload.get("__op")) : null;
        Long tsMs = payload.has("__source_ts_ms") ? numero(payload.get("__source_ts_ms")) : null;
        Map<String, Object> linha = objetoOuEmbrulho(payload);
        boolean apagado = "true".equals(String.valueOf(linha.get("__deleted")));
        return new EventoCdcDto(id, topico, particao, offset, instante, EventoCdcDto.PLANO, chaveConvertida, op, null,
                apagado ? null : linha, null, tsMs, headers, bytes, schemas, cru, null);
    }

    /** LSN numérico → formato do Postgres: os 32 bits altos e os baixos em hexadecimal ("0/1C14DD8"). */
    public static String lsnTexto(Long lsn) {
        if (lsn == null) {
            return null;
        }
        return Long.toHexString(lsn >>> 32).toUpperCase(Locale.ROOT) + "/" + Long.toHexString(lsn & 0xFFFFFFFFL).toUpperCase(Locale.ROOT);
    }

    /** Formato do Postgres → número ("0/1C14DD8" → 29445592); null se inválido. */
    public static Long lsnNumero(String lsn) {
        if (lsn == null || !lsn.contains("/")) {
            return null;
        }
        String[] partes = lsn.split("/");
        try {
            return (Long.parseLong(partes[0], 16) << 32) + Long.parseLong(partes[1], 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Object chave(String chave) {
        if (chave == null) {
            return null;
        }
        JsonNode no = ler(chave);
        if (no == null) {
            return chave;
        }
        if (no.isObject() && no.has("schema") && no.has("payload")) {
            no = no.get("payload");
        }
        return JsonUtils.paraJava(no);
    }

    private static FonteEventoDto fonte(JsonNode source) {
        if (source == null || !source.isObject()) {
            return null;
        }
        Long lsn = numero(source.get("lsn"));
        return new FonteEventoDto(texto(source.get("name")), lsn, lsnTexto(lsn), numero(source.get("txId")), texto(source.get("schema")),
                texto(source.get("table")), texto(source.get("snapshot")), numero(source.get("ts_ms")));
    }

    private static JsonNode ler(String texto) {
        String aparado = texto.trim();
        if (!aparado.startsWith("{") && !aparado.startsWith("[") && !aparado.startsWith("\"")) {
            return null;
        }
        try {
            return JsonUtils.MAPPER.readTree(aparado);
        } catch (JacksonException e) {
            return null;
        }
    }

    private static Map<String, Object> objeto(JsonNode no) {
        if (no == null || no.isNull() || !no.isObject()) {
            return null;
        }
        return JsonUtils.paraMapa(no);
    }

    private static Map<String, Object> objetoOuEmbrulho(JsonNode no) {
        if (no.isObject()) {
            return JsonUtils.paraMapa(no);
        }
        java.util.LinkedHashMap<String, Object> mapa = new java.util.LinkedHashMap<>();
        mapa.put("valor", JsonUtils.paraJava(no));
        return mapa;
    }

    private static String texto(JsonNode no) {
        return no == null || no.isNull() ? null : no.isString() ? no.asString() : no.toString();
    }

    private static Long numero(JsonNode no) {
        if (no == null || no.isNull()) {
            return null;
        }
        if (no.isNumber()) {
            return no.asLong();
        }
        try {
            return Long.parseLong(no.asString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
