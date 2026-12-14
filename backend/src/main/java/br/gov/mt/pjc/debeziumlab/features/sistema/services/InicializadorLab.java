package br.gov.mt.pjc.debeziumlab.features.sistema.services;

import br.gov.mt.pjc.debeziumlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.debeziumlab.features.sistema.enums.SituacaoPassoEnum;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Na subida, numa thread separada: espera o Postgres e o Kafka Connect responderem e roda o preparar com retentativa
 * e backoff. O backend fica UP sem esperar (o badge mostra DEGRADADO enquanto os conectores não sobem).
 */
@ApplicationScoped
public class InicializadorLab {

    private static final Logger LOG = Logger.getLogger(InicializadorLab.class);
    private static final int TENTATIVAS = 60;

    @ConfigProperty(name = "lab.inicializar")
    boolean inicializar;

    @Inject
    ExecutorSql sql;

    @Inject
    ConnectClient connect;

    @Inject
    PreparacaoService preparacao;

    private volatile Thread tarefa;

    void aoIniciar(@Observes StartupEvent evento) {
        if (!inicializar) {
            LOG.info("lab.inicializar=false: o lab não será preparado automaticamente");
            return;
        }
        tarefa = Thread.ofVirtual().name("preparar-lab").start(this::prepararQuandoPronto);
    }

    void aoParar(@Observes ShutdownEvent evento) {
        if (tarefa != null) {
            tarefa.interrupt();
        }
    }

    private void prepararQuandoPronto() {
        for (int tentativa = 1; tentativa <= TENTATIVAS && !Thread.currentThread().isInterrupted(); tentativa++) {
            boolean banco = postgresNoAr();
            boolean worker = connect.silencioso("/connectors") != null;
            if (banco && worker) {
                try {
                    PreparacaoDto resultado = preparacao.preparar();
                    long existentes = resultado.passos().stream()
                            .filter(passo -> SituacaoPassoEnum.JA_EXISTIA.name().equals(passo.situacao())).count();
                    LOG.infof("Lab preparado: %d passos verificados, %d criados ou atualizados",
                            resultado.passos().size(), resultado.passos().size() - existentes);
                    return;
                } catch (RuntimeException e) {
                    LOG.warnf("Preparação do lab falhou (tentativa %d de %d): %s", tentativa, TENTATIVAS, e.getMessage());
                }
            } else {
                LOG.infof("Aguardando o Postgres (%s) e o Kafka Connect (%s) (tentativa %d de %d)",
                        banco ? "ok" : "fora", worker ? "ok" : "fora", tentativa, TENTATIVAS);
            }
            try {
                Thread.sleep(Math.min(1000L * tentativa, 10_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        LOG.warn("O lab não foi preparado automaticamente. Use Preparar dados na tela Início.");
    }

    private boolean postgresNoAr() {
        try {
            sql.silencioso(sessao -> sessao.sql("SELECT 1"));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
