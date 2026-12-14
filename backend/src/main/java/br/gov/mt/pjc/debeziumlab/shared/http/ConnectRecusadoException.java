package br.gov.mt.pjc.debeziumlab.shared.http;

import lombok.Getter;

/** O Kafka Connect respondeu com erro (config inválida, conector inexistente, estado errado para a operação). */
@Getter
public class ConnectRecusadoException extends RuntimeException {

    private final int status;
    private final String metodo;
    private final String caminho;

    public ConnectRecusadoException(int status, String mensagem, String metodo, String caminho) {
        super(mensagem);
        this.status = status;
        this.metodo = metodo;
        this.caminho = caminho;
    }

    /** Status HTTP da resposta do backend (tabela de erros do docs/API.md). */
    public int statusHttp() {
        return switch (status) {
            case 404 -> 404;
            case 409 -> 409;
            // As operações de offset (KIP-875) respondem 400 quando o conector não está STOPPED: é um conflito de estado
            case 400 -> caminho != null && caminho.endsWith("/offsets") ? 409 : 400;
            case 500 -> 502;
            default -> status >= 400 && status < 500 ? status : 502;
        };
    }
}
