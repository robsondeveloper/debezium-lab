package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

import java.util.List;

/** Uma publication e as tabelas que ela envia ao pgoutput. */
public record PublicationDto(String nome, List<String> tabelas) {
}
