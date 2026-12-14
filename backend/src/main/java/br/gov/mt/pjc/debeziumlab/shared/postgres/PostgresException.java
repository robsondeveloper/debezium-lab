package br.gov.mt.pjc.debeziumlab.shared.postgres;

import lombok.Getter;

import java.sql.SQLException;

/** O Postgres recusou um comando. Guarda o SQLSTATE para o manipulador escolher o status HTTP. */
@Getter
public class PostgresException extends RuntimeException {

    private final String sqlState;

    public PostgresException(SQLException causa) {
        super(mensagem(causa), causa);
        this.sqlState = causa.getSQLState();
    }

    /** Status HTTP pela classe do SQLSTATE (tabela de erros do docs/API.md). */
    public int statusHttp() {
        if (sqlState == null) {
            return 502;
        }
        return switch (sqlState) {
            // unique_violation, foreign_key_violation, duplicate_object (slot/publication já existe), object_in_use (slot ativo)
            case "23505", "23503", "42710", "55006", "40001", "40P01" -> 409;
            // undefined_object (slot não existe)
            case "42704" -> 404;
            case "42501" -> 403;
            case "57014" -> 504;
            default -> sqlState.startsWith("22") || sqlState.startsWith("23") || sqlState.startsWith("42") || sqlState.startsWith("0A")
                    ? 400 : sqlState.startsWith("57") || sqlState.startsWith("53") ? 503 : 400;
        };
    }

    /** Mensagem do servidor sem o prefixo "ERROR: " e sem as linhas de posição. */
    public static String mensagem(SQLException e) {
        String texto = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        texto = texto.replaceFirst("^(ERROR|ERRO|FATAL):\\s+", "");
        int posicao = texto.indexOf("\n  Position:");
        if (posicao >= 0) {
            texto = texto.substring(0, posicao);
        }
        return texto.strip();
    }
}
