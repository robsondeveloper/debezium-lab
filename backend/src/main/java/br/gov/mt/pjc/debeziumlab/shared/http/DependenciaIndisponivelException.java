package br.gov.mt.pjc.debeziumlab.shared.http;

import lombok.Getter;

/** Não houve resposta: serviço parado, endereço errado ou timeout. */
@Getter
public class DependenciaIndisponivelException extends RuntimeException {

    private final String servico;
    private final String url;
    private final boolean timeout;

    public DependenciaIndisponivelException(String servico, String url, boolean timeout, Throwable causa) {
        super((timeout ? "O " + servico + " não respondeu a tempo em " : "Não foi possível comunicar com o " + servico + " em ")
                + url + ". " + dica(servico), causa);
        this.servico = servico;
        this.url = url;
        this.timeout = timeout;
    }

    private static String dica(String servico) {
        String compose = servico.equals(ConnectClient.SERVICO) ? "connect" : "debezium-server";
        return "O " + servico + " está em execução? Ele leva uns 30 s para subir (docker compose ps; docker compose logs "
                + compose + "; docker compose start " + compose + ").";
    }
}
