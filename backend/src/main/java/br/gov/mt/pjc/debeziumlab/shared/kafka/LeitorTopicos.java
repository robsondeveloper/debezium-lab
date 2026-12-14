package br.gov.mt.pjc.debeziumlab.shared.kafka;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Lê um tópico inteiro, do primeiro ao último offset (análise do snapshot, conciliação do outbox, busca de DDL,
 * conferência de duplicatas). Registra as chamadas Metadata, ListOffsets e Fetch no terminal.
 */
@ApplicationScoped
public class LeitorTopicos {

    /** Limite de segurança: os tópicos do lab têm centenas de eventos. */
    public static final int LIMITE_REGISTROS = 20_000;

    @Inject
    KafkaLab kafka;

    /** Todos os registros do tópico (vazio se o tópico não existir). */
    public List<ConsumerRecord<String, String>> lerTudo(String topico) {
        Consumer<ChamadaDto> destino = kafka.destinoRequisicao();
        try (ConsumidorInstrumentado<String, String> consumidor = kafka.consumidor("leitor", destino)) {
            consumidor.cli(CliUtils.consumir(topico));
            List<TopicPartition> particoes = particoes(consumidor, topico, destino);
            if (particoes.isEmpty()) {
                return List.of();
            }
            Map<TopicPartition, Long> fins = fins(consumidor, topico, particoes, destino);
            consumidor.consumer().assign(particoes);
            consumidor.consumer().seekToBeginning(particoes);
            List<ConsumerRecord<String, String>> lidos = new ArrayList<>();
            long limite = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (!chegouAoFim(consumidor, fins) && lidos.size() < LIMITE_REGISTROS && System.nanoTime() < limite) {
                ConsumerRecords<String, String> registros = consumidor.poll(Duration.ofMillis(500), topico, false);
                registros.forEach(lidos::add);
            }
            return lidos;
        }
    }

    /** Offset final de cada tópico (ListOffsets); tópicos inexistentes ficam de fora. */
    public Map<String, Long> mensagens(Collection<String> topicos) {
        Consumer<ChamadaDto> destino = kafka.destinoRequisicao();
        Map<String, Long> contagem = new TreeMap<>();
        try (ConsumidorInstrumentado<String, String> consumidor = kafka.consumidor("leitor", destino)) {
            for (String topico : topicos) {
                List<TopicPartition> particoes = particoesSilencioso(consumidor, topico);
                if (!particoes.isEmpty()) {
                    contagem.put(topico, fins(consumidor, topico, particoes, destino).values().stream().mapToLong(Long::longValue).sum());
                }
            }
        }
        return contagem;
    }

    /** Nomes dos tópicos de CDC existentes (Metadata). */
    public Set<String> topicosCdc() {
        Consumer<ChamadaDto> destino = kafka.destinoRequisicao();
        try (ConsumidorInstrumentado<String, String> consumidor = kafka.consumidor("leitor", destino)) {
            long inicio = System.nanoTime();
            try {
                Set<String> nomes = new TreeSet<>(consumidor.consumer().listTopics(Duration.ofSeconds(5)).keySet());
                nomes.removeIf(n -> !br.gov.mt.pjc.debeziumlab.shared.constants.Lab.topicoDoLab(n));
                destino.accept(Chamadas.kafka("Metadata", "cluster", CliUtils.listarTopicos(), consumidor.identidade(), List.of(), null,
                        nomes.size() + " tópicos de CDC: " + String.join(", ", nomes), 0, RegistroChamadas.duracaoMs(inicio), null));
                return nomes;
            } catch (RuntimeException e) {
                destino.accept(Chamadas.kafka("Metadata", "cluster", CliUtils.listarTopicos(), consumidor.identidade(), List.of(), null, null,
                        (int) ErrosKafka.erro(e).code(), RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(e)));
                throw ErrosKafka.traduzir(e, "Metadata", "cluster");
            }
        }
    }

    private static boolean chegouAoFim(ConsumidorInstrumentado<String, String> consumidor, Map<TopicPartition, Long> fins) {
        for (Map.Entry<TopicPartition, Long> fim : fins.entrySet()) {
            if (consumidor.consumer().position(fim.getKey()) < fim.getValue()) {
                return false;
            }
        }
        return true;
    }

    private static List<TopicPartition> particoes(ConsumidorInstrumentado<String, String> consumidor, String topico, Consumer<ChamadaDto> destino) {
        long inicio = System.nanoTime();
        try {
            List<PartitionInfo> info = consumidor.consumer().partitionsFor(topico, Duration.ofSeconds(5));
            List<TopicPartition> particoes = info == null ? List.of()
                    : info.stream().map(p -> new TopicPartition(p.topic(), p.partition())).toList();
            destino.accept(Chamadas.kafka("Metadata", topico, CliUtils.kafka("kafka-topics.sh", "--describe --topic " + topico),
                    consumidor.identidade(), List.of(), null, particoes.isEmpty() ? "tópico não existe (ainda)" : particoes.size()
                            + (particoes.size() == 1 ? " partição" : " partições"), 0, RegistroChamadas.duracaoMs(inicio), null));
            return particoes;
        } catch (RuntimeException e) {
            destino.accept(Chamadas.kafka("Metadata", topico, CliUtils.kafka("kafka-topics.sh", "--describe --topic " + topico),
                    consumidor.identidade(), List.of(), null, null, (int) ErrosKafka.erro(e).code(), RegistroChamadas.duracaoMs(inicio),
                    ErrosKafka.descrever(e)));
            throw ErrosKafka.traduzir(e, "Metadata", topico);
        }
    }

    private static List<TopicPartition> particoesSilencioso(ConsumidorInstrumentado<String, String> consumidor, String topico) {
        try {
            List<PartitionInfo> info = consumidor.consumer().partitionsFor(topico, Duration.ofSeconds(5));
            return info == null ? List.of() : info.stream().map(p -> new TopicPartition(p.topic(), p.partition())).toList();
        } catch (RuntimeException e) {
            throw ErrosKafka.traduzir(e, "Metadata", topico);
        }
    }

    private static Map<TopicPartition, Long> fins(ConsumidorInstrumentado<String, String> consumidor, String topico,
                                                  List<TopicPartition> particoes, Consumer<ChamadaDto> destino) {
        long inicio = System.nanoTime();
        try {
            Map<TopicPartition, Long> fins = consumidor.consumer().endOffsets(particoes, Duration.ofSeconds(5));
            List<String> cabecalhos = new ArrayList<>();
            fins.entrySet().stream().sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(TopicPartition::toString)))
                    .forEach(e -> cabecalhos.add(e.getKey() + " → offset final " + e.getValue()));
            long total = fins.values().stream().mapToLong(Long::longValue).sum();
            destino.accept(Chamadas.kafka("ListOffsets", topico, CliUtils.offsets(topico), consumidor.identidade(), cabecalhos, null,
                    total + (total == 1 ? " registro" : " registros"), 0, RegistroChamadas.duracaoMs(inicio), null));
            return fins;
        } catch (RuntimeException e) {
            destino.accept(Chamadas.kafka("ListOffsets", topico, CliUtils.offsets(topico), consumidor.identidade(), List.of(), null, null,
                    (int) ErrosKafka.erro(e).code(), RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(e)));
            throw ErrosKafka.traduzir(e, "ListOffsets", topico);
        }
    }
}
