package br.gov.mt.pjc.debeziumlab.shared.cdc;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;

import java.util.Map;

/**
 * Um registro de um tópico de CDC já separado em chave, before, after, source e op (o "envelope" do Debezium).
 *
 * @param formato ENVELOPE (before/after/source/op), PLANO (ExtractNewRecordState), OUTBOX (EventRouter) ou TOMBSTONE
 * @param chave   JSON da chave ({"id": 7}) convertido em Map, ou texto
 * @param bytes   tamanho do valor em bytes (0 no tombstone)
 * @param schemas o valor veio no envelope {"schema":..., "payload":...} do JsonConverter
 * @param cru     valor JSON cru (truncado)
 * @param chamada a entrega, só no SSE (metodo EVENTO)
 */
public record EventoCdcDto(String id, String topico, int particao, long offset, String timestamp, String formato, Object chave,
                           String op, Map<String, Object> before, Map<String, Object> after, FonteEventoDto source, Long tsMs,
                           Map<String, String> headers, int bytes, boolean schemas, String cru, ChamadaDto chamada) {

    public static final String ENVELOPE = "ENVELOPE";
    public static final String PLANO = "PLANO";
    public static final String OUTBOX = "OUTBOX";
    public static final String TOMBSTONE = "TOMBSTONE";

    /** O mesmo evento com a chamada da entrega (SSE). */
    public EventoCdcDto comChamada(ChamadaDto novaChamada) {
        return new EventoCdcDto(id, topico, particao, offset, timestamp, formato, chave, op, before, after, source, tsMs, headers, bytes,
                schemas, cru, novaChamada);
    }

    /** Valor de um campo do after (ou do before, num delete). */
    public Object campo(String nome) {
        if (after != null && after.containsKey(nome)) {
            return after.get(nome);
        }
        return before == null ? null : before.get(nome);
    }

    /** O "id" da chave ({"id": 7} → "7"), ou a chave em texto. */
    public String idChave() {
        if (chave instanceof Map<?, ?> mapa && mapa.containsKey("id")) {
            return String.valueOf(mapa.get("id"));
        }
        return chave == null ? null : String.valueOf(chave);
    }
}
