package br.gov.mt.pjc.debeziumlab.shared.cdc;

import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.kafka.ConsumidorInstrumentado;
import br.gov.mt.pjc.debeziumlab.shared.kafka.KafkaLab;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.operators.multi.processors.BroadcastProcessor;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * O consumidor de CDC do backend: uma thread que lê todos os tópicos {@code lab.*} e {@code lab-transformado.*}
 * (sem consumer group: assign + seek), separa cada registro com o {@link EnvelopeDebezium}, guarda os últimos eventos
 * de cada tópico e entrega os novos pelo SSE de {@code /v1/eventos/fluxo}.
 *
 * <p>Os tópicos de CDC nascem com o primeiro evento da tabela. A cada 3 s a lista de tópicos é relida: um tópico
 * que já existia na subida começa perto do fim (os últimos {@code lab.cdc.buffer} registros, para o histórico); um
 * tópico que apareceu depois começa do início (todos os registros dele são novos).
 */
@ApplicationScoped
public class ConsumidorCdc {

    private static final Logger LOG = Logger.getLogger(ConsumidorCdc.class);
    private static final long INTERVALO_DESCOBERTA_MS = 3000;

    @ConfigProperty(name = "lab.cdc.consumir")
    boolean consumir;

    @ConfigProperty(name = "lab.cdc.buffer")
    int tamanhoBuffer;

    @Inject
    KafkaLab kafka;

    private final Map<String, Deque<EventoCdcDto>> buffer = new ConcurrentHashMap<>();
    private final BroadcastProcessor<EventoCdcDto> difusor = BroadcastProcessor.create();
    private final List<Espera> esperas = new CopyOnWriteArrayList<>();
    private volatile Thread tarefa;
    private volatile boolean ativo;
    private volatile boolean limparPedido;

    void aoIniciar(@Observes StartupEvent evento) {
        if (!consumir) {
            LOG.info("lab.cdc.consumir=false: o consumidor de CDC não será iniciado");
            return;
        }
        ativo = true;
        tarefa = Thread.ofVirtual().name("consumidor-cdc").start(this::executar);
    }

    void aoParar(@Observes ShutdownEvent evento) {
        ativo = false;
        if (tarefa != null) {
            tarefa.interrupt();
        }
        difusor.onComplete();
    }

    /** Fluxo de eventos novos dos tópicos pedidos (vazio = todos). */
    public Multi<EventoCdcDto> fluxo(Set<String> topicos) {
        return difusor.filter(e -> topicos.isEmpty() || topicos.contains(e.topico()))
                .onOverflow().buffer(2000);
    }

    /** Últimos eventos guardados do tópico, do mais antigo para o mais novo. */
    public List<EventoCdcDto> recentes(String topico, int quantidade) {
        Deque<EventoCdcDto> fila = buffer.get(topico);
        if (fila == null) {
            return List.of();
        }
        synchronized (fila) {
            List<EventoCdcDto> todos = new ArrayList<>(fila);
            return List.copyOf(todos.subList(Math.max(0, todos.size() - quantidade), todos.size()));
        }
    }

    /** Último evento do tópico que satisfaz o filtro (procura no buffer, do mais novo para o mais antigo). */
    public EventoCdcDto ultimo(String topico, Predicate<EventoCdcDto> filtro) {
        List<EventoCdcDto> todos = recentes(topico, Integer.MAX_VALUE);
        for (int i = todos.size() - 1; i >= 0; i--) {
            if (filtro.test(todos.get(i))) {
                return todos.get(i);
            }
        }
        return null;
    }

    /**
     * Registra a espera por um evento NOVO do tópico que satisfaça o filtro e devolve na hora: chame ANTES do DML que
     * gera o evento (senão ele pode chegar antes da espera existir). O futuro completa com {@code null} no prazo.
     * Usado pelas telas de comparação (módulos 6 e 9) e pelos testes.
     */
    public CompletableFuture<EventoCdcDto> esperar(String topico, Predicate<EventoCdcDto> filtro, Duration limite) {
        Espera espera = new Espera(topico, filtro);
        esperas.add(espera);
        return espera.futuro.completeOnTimeout(null, limite.toMillis(), TimeUnit.MILLISECONDS)
                .whenComplete((evento, erro) -> esperas.remove(espera));
    }

    /** Descarta o histórico (o recriar apagou os tópicos); a thread refaz as atribuições na próxima volta. */
    public void limpar() {
        buffer.clear();
        limparPedido = true;
    }

    public boolean ativo() {
        return ativo && tarefa != null && tarefa.isAlive();
    }

    // ------------------------------------------------------------------ laço

    private void executar() {
        while (ativo && !Thread.currentThread().isInterrupted()) {
            try (ConsumidorInstrumentado<String, String> consumidor = kafka.consumidor("cdc-sse", chamada -> {
            })) {
                laco(consumidor);
            } catch (RuntimeException e) {
                if (!ativo) {
                    return;
                }
                LOG.warnf("Consumidor de CDC reiniciando em 3 s: %s", e.getMessage());
                dormir(3000);
            }
        }
    }

    private void laco(ConsumidorInstrumentado<String, String> consumidor) {
        Set<TopicPartition> atribuidas = new HashSet<>();
        boolean primeiraVez = true;
        long proximaDescoberta = 0;
        while (ativo && !Thread.currentThread().isInterrupted()) {
            if (limparPedido) {
                limparPedido = false;
                atribuidas.clear();
                consumidor.consumer().unsubscribe();
                proximaDescoberta = 0;
            }
            if (System.currentTimeMillis() >= proximaDescoberta) {
                atribuir(consumidor, atribuidas, primeiraVez);
                primeiraVez = false;
                proximaDescoberta = System.currentTimeMillis() + INTERVALO_DESCOBERTA_MS;
            }
            if (atribuidas.isEmpty()) {
                dormir(500);
                continue;
            }
            ConsumerRecords<String, String> registros = consumidor.consumer().poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> registro : registros) {
                entregar(registro);
            }
        }
    }

    /** Relê a lista de tópicos e atribui as partições novas (as que sumiram saem da atribuição). */
    private void atribuir(ConsumidorInstrumentado<String, String> consumidor, Set<TopicPartition> atribuidas, boolean primeiraVez) {
        Map<String, List<PartitionInfo>> topicos = consumidor.consumer().listTopics(Duration.ofSeconds(5));
        Set<TopicPartition> existentes = new HashSet<>();
        topicos.forEach((nome, particoes) -> {
            if (Lab.topicoDoLab(nome)) {
                particoes.forEach(p -> existentes.add(new TopicPartition(p.topic(), p.partition())));
            }
        });
        if (existentes.equals(atribuidas)) {
            return;
        }
        Set<TopicPartition> novas = new HashSet<>(existentes);
        novas.removeAll(atribuidas);
        Map<TopicPartition, Long> posicoes = new LinkedHashMap<>();
        for (TopicPartition tp : atribuidas) {
            if (existentes.contains(tp)) {
                posicoes.put(tp, consumidor.consumer().position(tp));
            }
        }
        consumidor.consumer().assign(existentes);
        posicoes.forEach((tp, posicao) -> consumidor.consumer().seek(tp, posicao));
        if (!novas.isEmpty()) {
            if (primeiraVez) {
                // Na subida: começa perto do fim para recarregar o histórico recente
                Map<TopicPartition, Long> fins = consumidor.consumer().endOffsets(novas);
                Map<TopicPartition, Long> inicios = consumidor.consumer().beginningOffsets(novas);
                for (TopicPartition tp : novas) {
                    consumidor.consumer().seek(tp, Math.max(inicios.get(tp), fins.get(tp) - tamanhoBuffer));
                }
            } else {
                consumidor.consumer().seekToBeginning(novas);
            }
            LOG.infof("Consumidor de CDC lendo %d partições (%d novas)", existentes.size(), novas.size());
        }
        atribuidas.clear();
        atribuidas.addAll(existentes);
    }

    private void entregar(ConsumerRecord<String, String> registro) {
        Map<String, String> headers = new LinkedHashMap<>();
        for (Header header : registro.headers()) {
            headers.put(header.key(), header.value() == null ? null : new String(header.value(), StandardCharsets.UTF_8));
        }
        EventoCdcDto evento = EnvelopeDebezium.converter(registro.topic(), registro.partition(), registro.offset(), registro.timestamp(),
                registro.key(), registro.value(), headers);
        evento = evento.comChamada(chamada(evento));
        Deque<EventoCdcDto> fila = buffer.computeIfAbsent(registro.topic(), t -> new ArrayDeque<>());
        synchronized (fila) {
            fila.addLast(evento);
            while (fila.size() > tamanhoBuffer) {
                fila.removeFirst();
            }
        }
        difusor.onNext(evento);
        for (Espera espera : esperas) {
            if (espera.topico.equals(evento.topico()) && espera.filtro.test(evento)) {
                espera.futuro.complete(evento);
            }
        }
    }

    private static ChamadaDto chamada(EventoCdcDto evento) {
        List<String> cabecalhos = new ArrayList<>();
        cabecalhos.add("offset " + evento.offset());
        cabecalhos.add("chave: " + (evento.chave() == null ? "(sem chave)" : evento.chave()));
        if (evento.op() != null) {
            cabecalhos.add("op: " + evento.op());
        }
        if (evento.source() != null && evento.source().lsnTexto() != null) {
            cabecalhos.add("lsn: " + evento.source().lsnTexto() + " · txId " + evento.source().txId());
        }
        evento.headers().forEach((nome, valor) -> {
            if (!nome.startsWith("__debezium.context")) {
                cabecalhos.add("header " + nome + ": " + valor);
            }
        });
        String resposta = switch (evento.formato()) {
            case EventoCdcDto.TOMBSTONE -> "tombstone (valor nulo): a compactação do Kafka pode apagar a chave";
            case EventoCdcDto.OUTBOX -> "evento da outbox (" + evento.bytes() + " bytes)";
            default -> "op=" + evento.op() + " (" + evento.bytes() + " bytes)";
        };
        return new ChamadaDto(ChamadaDto.ALVO_KAFKA, CliUtils.acompanhar(evento.topico()), ChamadaDto.METODO_EVENTO,
                evento.topico() + "-" + evento.particao(), null, 0, "consumer lab-cdc-sse", cabecalhos, null, resposta, null);
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record Espera(String topico, Predicate<EventoCdcDto> filtro, CompletableFuture<EventoCdcDto> futuro) {
        Espera(String topico, Predicate<EventoCdcDto> filtro) {
            this(topico, filtro, new CompletableFuture<>());
        }
    }
}
