package br.gov.mt.pjc.debeziumlab.shared.valkey;

/** O Valkey não respondeu: vira 503 com a orientação para o aluno. */
public class ValkeyIndisponivelException extends RuntimeException {

    public ValkeyIndisponivelException(String comando, Throwable causa) {
        super("O Valkey não respondeu ao " + comando + " (" + (causa == null ? "sem detalhe" : causa.getMessage())
                + "). Ele está no ar? docker compose ps; docker compose start valkey", causa);
    }
}
