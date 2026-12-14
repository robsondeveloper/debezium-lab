package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

/** Um plugin instalado no worker do Connect (GET /connector-plugins). */
public record PluginDto(String classe, String tipo, String versao) {
}
