package br.gov.mt.pjc.debeziumlab.features.falhas.services;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConectoresService;
import br.gov.mt.pjc.debeziumlab.features.falhas.dtos.ConferenciaDto;
import br.gov.mt.pjc.debeziumlab.features.falhas.dtos.EstadoFalhasDto;
import br.gov.mt.pjc.debeziumlab.features.falhas.dtos.RepeticaoDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EnvelopeDebezium;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.SlotDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.http.DependenciaIndisponivelException;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ConsultasPostgres;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Módulo 10: o que acontece com o WAL e com os eventos quando o Connect ou o conector caem. */
@ApplicationScoped
public class FalhasService {

    public static final int LIMITE_EXEMPLOS = 10;

    @ConfigProperty(name = "lab.heartbeat-ms")
    int heartbeatMs;

    @Inject
    ExecutorSql sql;

    @Inject
    ConsultasPostgres consultas;

    @Inject
    ConnectClient connect;

    @Inject
    LeitorTopicos leitor;

    public EstadoFalhasDto estado() {
        Map<String, Object> pg = new LinkedHashMap<>();
        List<SlotDto> slots = sql.comConexao(sessao -> {
            pg.put("lsn", consultas.lsnAtual(sessao).texto());
            pg.put("max", sessao.sql("SHOW max_slot_wal_keep_size").texto());
            return consultas.slots(sessao);
        });
        boolean disponivel = true;
        List<ConectorResumoDto> conectores = List.of();
        try {
            conectores = ConectoresService.resumos(connect.get("/connectors?expand=status&expand=info"));
        } catch (DependenciaIndisponivelException e) {
            disponivel = false;
        }
        return new EstadoFalhasDto((String) pg.get("lsn"), slots, disponivel, conectores, heartbeatMs, (String) pg.get("max"),
                OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
    }

    /** Conta os eventos com source.lsn no intervalo e separa as repetições (mesma chave e LSN). */
    public ConferenciaDto conferir(String topico, long lsnInicial, long lsnFinal) {
        if (lsnFinal < lsnInicial) {
            throw new IllegalArgumentException("lsnFinal deve ser maior ou igual a lsnInicial");
        }
        Map<String, Integer> contagem = new LinkedHashMap<>();
        int noIntervalo = 0;
        for (ConsumerRecord<String, String> registro : leitor.lerTudo(topico)) {
            EventoCdcDto evento = EnvelopeDebezium.converter(registro.topic(), registro.partition(), registro.offset(), registro.timestamp(),
                    registro.key(), registro.value(), Map.of());
            if (evento.source() == null || evento.source().lsn() == null) {
                continue;
            }
            long lsn = evento.source().lsn();
            if (lsn >= lsnInicial && lsn <= lsnFinal) {
                noIntervalo++;
                contagem.merge(chaveTexto(evento) + "@" + lsn, 1, Integer::sum);
            }
        }
        List<RepeticaoDto> exemplos = new ArrayList<>();
        for (Map.Entry<String, Integer> item : contagem.entrySet()) {
            if (item.getValue() > 1 && exemplos.size() < LIMITE_EXEMPLOS) {
                int arroba = item.getKey().lastIndexOf('@');
                exemplos.add(new RepeticaoDto(item.getKey().substring(0, arroba), Long.parseLong(item.getKey().substring(arroba + 1)), item.getValue()));
            }
        }
        return new ConferenciaDto(topico, lsnInicial, lsnFinal, noIntervalo, contagem.size(), noIntervalo - contagem.size(), exemplos);
    }

    private static String chaveTexto(EventoCdcDto evento) {
        return evento.chave() instanceof Map<?, ?> mapa && mapa.containsKey("id") ? "{\"id\":" + mapa.get("id") + "}" : String.valueOf(evento.chave());
    }
}
