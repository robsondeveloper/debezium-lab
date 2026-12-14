package br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos;

import jakarta.validation.constraints.Min;

/** clienteId opcional: sem ele, um cliente sorteado. */
public record ComparacaoRequestDto(@Min(value = 1, message = "O id deve ser um número positivo") Integer clienteId) {
}
