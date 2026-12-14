package br.gov.mt.pjc.debeziumlab.shared.kafka;

import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Ponto único de instrumentação do {@link KafkaConsumer}: cada {@code poll} que devolve registros vira UMA chamada
 * {@code Fetch} com a contagem e os offsets por partição; cada commit vira {@code OffsetCommit}. Não é thread-safe
 * (como o próprio KafkaConsumer): cada consumidor simulado tem o seu, numa thread só.
 */
public class ConsumidorInstrumentado<K, V> implements AutoCloseable {

    private final KafkaConsumer<K, V> consumer;
    private final String clientId;
    private Consumer<ChamadaDto> destino;
    private String cli;
    private String identidade;

    ConsumidorInstrumentado(KafkaConsumer<K, V> consumer, String clientId, Consumer<ChamadaDto> destino) {
        this.consumer = consumer;
        this.clientId = clientId;
        this.destino = destino;
        this.identidade = "consumer " + clientId;
    }

    public KafkaConsumer<K, V> consumer() {
        return consumer;
    }

    /** CLI mostrada nas próximas chamadas Fetch. */
    public ConsumidorInstrumentado<K, V> cli(String cli) {
        this.cli = cli;
        return this;
    }

    public ConsumidorInstrumentado<K, V> identidade(String identidade) {
        this.identidade = identidade;
        return this;
    }

    public ConsumidorInstrumentado<K, V> destino(Consumer<ChamadaDto> destino) {
        this.destino = destino;
        return this;
    }

    public String identidade() {
        return identidade;
    }

    public String clientId() {
        return clientId;
    }

    /** poll + uma chamada Fetch (quando vierem registros, ou sempre se {@code registrarVazio}). */
    public ConsumerRecords<K, V> poll(Duration espera, String caminho, boolean registrarVazio) {
        long inicio = System.nanoTime();
        ConsumerRecords<K, V> registros;
        try {
            registros = consumer.poll(espera);
        } catch (RuntimeException e) {
            destino.accept(Chamadas.kafka("Fetch", caminho, cli, identidade, List.of(), null, null, (int) ErrosKafka.erro(e).code(),
                    RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(e)));
            throw ErrosKafka.traduzir(e, "Fetch", caminho);
        }
        if (!registros.isEmpty() || registrarVazio) {
            destino.accept(Chamadas.kafka("Fetch", caminho, cli, identidade, resumo(registros), null,
                    registros.count() + (registros.count() == 1 ? " registro" : " registros"), 0, RegistroChamadas.duracaoMs(inicio), null));
        }
        return registros;
    }

    /** commitSync dos offsets informados (próximo offset a ler de cada partição). */
    public void commitar(Map<TopicPartition, OffsetAndMetadata> offsets, String grupo, String cliCommit) {
        if (offsets.isEmpty()) {
            return;
        }
        long inicio = System.nanoTime();
        List<String> cabecalhos = new ArrayList<>();
        Map<TopicPartition, OffsetAndMetadata> ordenados = new TreeMap<>(java.util.Comparator.comparing(TopicPartition::toString));
        ordenados.putAll(offsets);
        ordenados.forEach((tp, om) -> cabecalhos.add(tp + " → " + om.offset()));
        try {
            consumer.commitSync(offsets);
            destino.accept(Chamadas.kafka("OffsetCommit", grupo, cliCommit, identidade, cabecalhos, null,
                    offsets.size() + (offsets.size() == 1 ? " partição commitada" : " partições commitadas"), 0, RegistroChamadas.duracaoMs(inicio), null));
        } catch (RuntimeException e) {
            destino.accept(Chamadas.kafka("OffsetCommit", grupo, cliCommit, identidade, cabecalhos, null, null, (int) ErrosKafka.erro(e).code(),
                    RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(e)));
            throw ErrosKafka.traduzir(e, "OffsetCommit", grupo);
        }
    }

    /** "lab.pedidos-3: 5 registros (offsets 0–4)" por partição. */
    public static <K, V> List<String> resumo(ConsumerRecords<K, V> registros) {
        List<String> linhas = new ArrayList<>();
        for (TopicPartition tp : registros.partitions()) {
            List<ConsumerRecord<K, V>> daParticao = registros.records(tp);
            long primeiro = daParticao.getFirst().offset();
            long ultimo = daParticao.getLast().offset();
            linhas.add(tp + ": " + daParticao.size() + (daParticao.size() == 1 ? " registro" : " registros")
                    + " (offset" + (primeiro == ultimo ? " " + primeiro : "s " + primeiro + "–" + ultimo) + ")");
        }
        return linhas;
    }

    @Override
    public void close() {
        try {
            consumer.close(org.apache.kafka.clients.consumer.CloseOptions.timeout(Duration.ofSeconds(3)));
        } catch (RuntimeException e) {
            // broker parado: fechar não pode falhar a operação do aluno
        }
    }
}
