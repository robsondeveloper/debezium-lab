package br.gov.mt.pjc.debeziumlab.features.sistema.dtos;

import java.util.List;

/** Endereços, usuários do banco (senhas fixas de estudo) e comandos prontos para copiar. */
public record CredenciaisDto(List<EnderecoDto> enderecos, List<UsuarioDto> usuarios, List<String> comandos, String observacao) {
}
