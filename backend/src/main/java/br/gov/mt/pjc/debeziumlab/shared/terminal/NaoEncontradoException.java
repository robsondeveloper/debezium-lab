package br.gov.mt.pjc.debeziumlab.shared.terminal;

/** O objeto pedido não existe (linha, slot, conector): vira 404. */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
