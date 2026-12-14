package br.gov.mt.pjc.debeziumlab.features.snapshot.dtos;

import java.util.List;
import java.util.Map;

/**
 * Leitura do tópico inteiro comparada com o banco.
 *
 * @param incrementais eventos op=r com source.snapshot = "incremental"
 * @param chaves       chaves com um último evento que não é delete
 */
public record AnaliseTopicoDto(String topico, String tabela, int eventosLidos, Map<String, Integer> porOp, int incrementais, int chaves,
                               long linhasNoBanco, List<DivergenciaDto> divergencias, boolean consistente) {
}
