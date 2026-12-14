package br.gov.mt.pjc.debeziumlab.features.console.services;

/** O console recusou o comando (lista de bloqueio): vira 403 com o motivo. */
public class ConsoleBloqueadoException extends RuntimeException {

    public ConsoleBloqueadoException(String mensagem) {
        super(mensagem);
    }
}
