package br.gov.mt.pjc.debeziumlab.shared.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Uma chamada feita pelo backend: um SQL no Postgres, uma requisição à API REST do Kafka Connect, uma operação do
 * protocolo do Kafka (Fetch, ListOffsets, Produce), um comando RESP no Valkey ou o health do Debezium Server.
 * É o que o terminal do frontend mostra.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChamadaDto {
    public static final String ALVO_POSTGRES = "POSTGRES";
    public static final String ALVO_CONNECT = "CONNECT";
    public static final String ALVO_KAFKA = "KAFKA";
    public static final String ALVO_VALKEY = "VALKEY";
    public static final String ALVO_SERVER = "SERVER";

    /** Método dos eventos entregues pelo consumidor de CDC (fluxo SSE). */
    public static final String METODO_EVENTO = "EVENTO";

    private String alvo;
    /** CLI equivalente (psql, curl, kafka-*.sh, valkey-cli no container) ou "# sem equivalente na CLI: ...". */
    private String cli;
    /** SQL, verbo HTTP, API do protocolo do Kafka (Fetch, Produce...), comando RESP (XRANGE...) ou EVENTO. */
    private String metodo;
    /** loja/tabela, /connectors/..., tópico-partição ou chave do stream. */
    private String caminho;
    /** Status HTTP, código de erro do protocolo do Kafka (0 = NONE) ou null (SQL, RESP, EVENTO). */
    private Integer status;
    private double duracaoMs;
    /** "lab_admin", "anônimo" (API do Connect), "consumer lab-leitor", "producer lab-dual-write", "default" (Valkey). */
    private String identidade;
    /** Cabeçalhos e metadados relevantes; os recebidos vêm com o prefixo "← ". */
    private List<String> cabecalhos;
    /** Enviado (mascarado e truncado). */
    private String corpo;
    /** Recebido (mascarado e truncado). */
    private String resposta;
    private String erro;
}
