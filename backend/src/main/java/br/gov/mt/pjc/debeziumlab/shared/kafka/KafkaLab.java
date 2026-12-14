package br.gov.mt.pjc.debeziumlab.shared.kafka;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Fábricas dos clientes do Kafka. Todo cliente recebe o {@code client.id} {@code lab-<papel>}, que aparece nos logs
 * do broker e na identidade das chamadas do terminal. Timeouts curtos: com o broker parado a operação falha em
 * segundos com uma mensagem clara.
 */
@ApplicationScoped
public class KafkaLab {

    @ConfigProperty(name = "kafka.bootstrap")
    String bootstrap;

    @Inject
    RegistroChamadas registro;

    public String bootstrap() {
        return bootstrap;
    }

    /** Produtor de texto (chave e valor String), acks=all e idempotente. */
    public ProdutorInstrumentado produtor(String papel, Consumer<ChamadaDto> destino) {
        Map<String, Object> configs = base("lab-" + papel);
        configs.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        configs.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        configs.put(ProducerConfig.ACKS_CONFIG, "all");
        configs.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 5000);
        configs.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 4000);
        configs.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 8000);
        configs.put(ProducerConfig.LINGER_MS_CONFIG, 0);
        return new ProdutorInstrumentado(new KafkaProducer<>(configs), "lab-" + papel, destino);
    }

    /** Consumidor de texto sem group.id: só assign/seek (leituras do tópico inteiro e o consumidor de CDC). */
    public ConsumidorInstrumentado<String, String> consumidor(String papel, Consumer<ChamadaDto> destino) {
        Map<String, Object> configs = base("lab-" + papel);
        configs.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        configs.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        configs.put(ConsumerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5000);
        configs.put(ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 8000);
        configs.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        configs.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        configs.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 500);
        // Ler não pode criar tópico: sem isso, perguntar pelas partições de um tópico apagado (recriar) o recria vazio
        configs.put(ConsumerConfig.ALLOW_AUTO_CREATE_TOPICS_CONFIG, false);
        return new ConsumidorInstrumentado<>(new KafkaConsumer<>(configs), "lab-" + papel, destino);
    }

    /** Destino padrão das chamadas: o registro da requisição, quando houver uma; senão, descarta. */
    public Consumer<ChamadaDto> destinoRequisicao() {
        if (!RegistroChamadas.ativo()) {
            return chamada -> {
            };
        }
        RegistroChamadas instancia = io.quarkus.arc.ClientProxy.unwrap(registro);
        return instancia::registrar;
    }

    /**
     * DeleteTopics dos tópicos informados (recriar) e espera o controller remover de fato (até 30 s): criar de novo
     * antes disso dá TOPIC_ALREADY_EXISTS. Devolve quantos foram apagados.
     */
    public int apagarTopicos(java.util.Collection<String> topicos, Consumer<ChamadaDto> destino) {
        if (topicos.isEmpty()) {
            return 0;
        }
        Map<String, Object> configs = base("lab-admin");
        configs.put(org.apache.kafka.clients.admin.AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 10000);
        configs.put(org.apache.kafka.clients.admin.AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 5000);
        String cli = br.gov.mt.pjc.debeziumlab.shared.util.CliUtils.kafka("kafka-topics.sh", "--delete --topic '(lab|lab-transformado)\\..*|__debezium-heartbeat\\.lab'");
        long inicio = System.nanoTime();
        try (org.apache.kafka.clients.admin.Admin admin = org.apache.kafka.clients.admin.Admin.create(configs)) {
            try {
                admin.deleteTopics(topicos).all().get(15, java.util.concurrent.TimeUnit.SECONDS);
                destino.accept(Chamadas.kafka("DeleteTopics", topicos.size() + " tópicos", cli, "admin lab-admin", java.util.List.copyOf(topicos),
                        String.join(", ", topicos), topicos.size() + " tópicos marcados para remoção", 0, RegistroChamadas.duracaoMs(inicio), null));
            } catch (Exception e) {
                Throwable causa = ErrosKafka.causa(e);
                destino.accept(Chamadas.kafka("DeleteTopics", topicos.size() + " tópicos", cli, "admin lab-admin", java.util.List.copyOf(topicos),
                        String.join(", ", topicos), null, (int) ErrosKafka.erro(causa).code(), RegistroChamadas.duracaoMs(inicio), ErrosKafka.descrever(causa)));
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                throw ErrosKafka.traduzir(causa, "DeleteTopics", String.join(", ", topicos));
            }
            long limite = System.nanoTime() + 30_000_000_000L;
            while (System.nanoTime() < limite) {
                try {
                    java.util.Set<String> atuais = admin.listTopics().names().get(5, java.util.concurrent.TimeUnit.SECONDS);
                    if (topicos.stream().noneMatch(atuais::contains)) {
                        break;
                    }
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    break;
                }
            }
        }
        return topicos.size();
    }

    public Map<String, Object> base(String clientId) {
        Map<String, Object> configs = new HashMap<>();
        configs.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        configs.put(CommonClientConfigs.CLIENT_ID_CONFIG, clientId);
        configs.put(CommonClientConfigs.RECONNECT_BACKOFF_MAX_MS_CONFIG, 2000);
        // Tópicos de CDC nascem com o primeiro evento: metadados renovados a cada 3 s para descobri-los logo
        configs.put(CommonClientConfigs.METADATA_MAX_AGE_CONFIG, 3000);
        return configs;
    }
}
