package br.gov.mt.pjc.debeziumlab.core.config;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;

/**
 * Define o prefixo {@code /v1} para todos os recursos REST e os metadados do Swagger.
 * As chamadas mostradas no terminal usam os endereços da tecnologia: {@code loja/clientes} (Postgres),
 * {@code /connectors/lab-loja/status} (Kafka Connect, porta 28083 no host), {@code lab.loja.clientes-0} (Kafka) e
 * {@code lab-server.loja.produtos} (stream no Valkey).
 */
@ApplicationPath("/v1")
@OpenAPIDefinition(info = @Info(
        title = "Debezium Lab API",
        version = "1.0",
        description = "API didática para aprender Change Data Capture com o Debezium: cada resposta mostra os SQL no Postgres, "
                + "as chamadas à API REST do Kafka Connect, as leituras dos tópicos de CDC no Kafka e os comandos no Valkey "
                + "feitos pelo backend, com a CLI equivalente (psql, curl, kafka-*.sh e valkey-cli nos containers)."))
public class OpenApiConfig extends Application {
}
