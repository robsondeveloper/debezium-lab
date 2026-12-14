package br.gov.mt.pjc.debeziumlab.features.server.dtos;

import java.util.List;

/** Uma entrada do stream: id (ms-seq), campos key e value (JSON do evento) e os headers __DEBEZIUM.CONTEXT.*. */
public record EntradaStreamDto(String id, String instante, String chave, String valor, String op, int bytes, List<String> campos) {
}
