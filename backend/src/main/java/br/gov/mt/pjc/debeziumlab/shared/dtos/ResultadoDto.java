package br.gov.mt.pjc.debeziumlab.shared.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Envelope didático: além dos dados, devolve cada chamada feita ao Kafka (operações do protocolo), ao Kafka
 * Streams e ao Apicurio e a duração total da requisição.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoDto<T> {
    private T dados;
    private List<ChamadaDto> chamadas;
    private double duracaoMs;
}
