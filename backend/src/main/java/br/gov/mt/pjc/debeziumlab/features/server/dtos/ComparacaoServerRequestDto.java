package br.gov.mt.pjc.debeziumlab.features.server.dtos;

import jakarta.validation.constraints.Min;

/** produtoId opcional: sem ele, um produto sorteado. */
public record ComparacaoServerRequestDto(@Min(value = 1, message = "O id deve ser um número positivo") Integer produtoId) {
}
