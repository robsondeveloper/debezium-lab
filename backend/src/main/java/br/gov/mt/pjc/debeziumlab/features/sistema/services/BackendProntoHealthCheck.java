package br.gov.mt.pjc.debeziumlab.features.sistema.services;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

/**
 * Pronto quando a aplicação subiu. Não depende do Kafka: se os brokers caírem, o backend continua respondendo e o
 * badge mostra INDISPONIVEL ou DEGRADADO (é o que o aluno precisa ver). GET /q/health/ready
 */
@Readiness
@ApplicationScoped
public class BackendProntoHealthCheck implements HealthCheck {

    @Override
    public HealthCheckResponse call() {
        return HealthCheckResponse.named("backend").up().withData("dependencias", "veja GET /v1/sistema/saude").build();
    }
}
