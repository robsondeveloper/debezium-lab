package br.gov.mt.pjc.debeziumlab.features.eventos.dtos;

import br.gov.mt.pjc.debeziumlab.shared.constants.Padroes;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Novo produto (INSERT). */
public record ProdutoRequestDto(
        @NotBlank(message = "Informe o SKU") @Pattern(regexp = Padroes.SKU, message = Padroes.MENSAGEM_SKU) String sku,
        @NotBlank(message = "Informe o nome") @Size(max = 120, message = "Nome com até 120 caracteres") String nome,
        @NotBlank(message = "Informe o preço") @Pattern(regexp = Padroes.PRECO, message = Padroes.MENSAGEM_PRECO) String preco,
        @NotNull(message = "Informe o estoque") @Min(value = 0, message = "Estoque não pode ser negativo") @Max(value = 1_000_000, message = "Estoque até 1.000.000") Integer estoque) {
}
