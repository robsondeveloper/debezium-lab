package br.gov.mt.pjc.debeziumlab.shared.kafka;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.header.Header;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Ponto único de instrumentação do {@link KafkaProducer}: cada {@code send} vira uma chamada {@code Produce} com a
 * partição, o offset e o timestamp do {@link RecordMetadata}. No lab, só o modo dual write do módulo 7 produz direto.
 */
public class ProdutorInstrumentado implements AutoCloseable {

    private final KafkaProducer<String, String> producer;
    private final String clientId;
    private final Consumer<ChamadaDto> destino;

    ProdutorInstrumentado(KafkaProducer<String, String> producer, String clientId, Consumer<ChamadaDto> destino) {
        this.producer = producer;
        this.clientId = clientId;
        this.destino = destino;
    }

    public String identidade() {
        return "producer " + clientId;
    }

    /** send + get (espera o ack) e registra a chamada Produce. */
    public RecordMetadata enviar(ProducerRecord<String, String> registro, String cli) {
        long inicio = System.nanoTime();
        List<String> cabecalhos = new ArrayList<>();
        cabecalhos.add("acks: all");
        cabecalhos.add("chave: " + (registro.key() == null ? "(sem chave)" : registro.key()));
        for (Header header : registro.headers()) {
            cabecalhos.add("header " + header.key() + ": " + (header.value() == null ? "null" : new String(header.value(), StandardCharsets.UTF_8)));
        }
        try {
            RecordMetadata metadata = producer.send(registro).get();
            cabecalhos.add("← offset " + metadata.offset());
            cabecalhos.add("← timestamp " + Instant.ofEpochMilli(metadata.timestamp()));
            destino.accept(Chamadas.kafka("Produce", metadata.topic() + "-" + metadata.partition(), cli, identidade(), cabecalhos,
                    registro.value(), "partição " + metadata.partition() + ", offset " + metadata.offset(), 0,
                    RegistroChamadas.duracaoMs(inicio), null));
            return metadata;
        } catch (ExecutionException | RuntimeException e) {
            Throwable causa = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
            destino.accept(Chamadas.kafka("Produce", registro.topic(), cli, identidade(), cabecalhos, registro.value(), null,
                    (int) ErrosKafka.erro(causa).code(), RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(causa)));
            throw ErrosKafka.traduzir(causa, "Produce", registro.topic());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TempoEsgotadoException("Produce interrompido", e);
        }
    }

    @Override
    public void close() {
        producer.close(Duration.ofSeconds(2));
    }
}
