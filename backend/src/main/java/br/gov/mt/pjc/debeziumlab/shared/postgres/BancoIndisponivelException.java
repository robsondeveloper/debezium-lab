package br.gov.mt.pjc.debeziumlab.shared.postgres;

/** Não foi possível abrir conexão com o Postgres: vira 503 com a orientação para o aluno. */
public class BancoIndisponivelException extends RuntimeException {

    public BancoIndisponivelException(Throwable causa) {
        super("O Postgres não respondeu (" + (causa == null ? "sem detalhe" : causa.getMessage()) + "). Ele está no ar? "
                + "docker compose ps; para religar: docker compose start postgres", causa);
    }
}
