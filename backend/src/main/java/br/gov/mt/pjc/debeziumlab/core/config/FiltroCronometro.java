package br.gov.mt.pjc.debeziumlab.core.config;

import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import jakarta.inject.Inject;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

/**
 * Marca o início de cada requisição para que {@code duracaoMs} meça a requisição inteira.
 */
public class FiltroCronometro {

    @Inject
    RegistroChamadas registroChamadas;

    @ServerRequestFilter
    public void iniciarCronometro() {
        registroChamadas.iniciar();
    }
}
