package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Um usuário do Postgres do lab e o papel dele. */
public record UsuarioDto(String usuario, String senha, String papel) {
}
