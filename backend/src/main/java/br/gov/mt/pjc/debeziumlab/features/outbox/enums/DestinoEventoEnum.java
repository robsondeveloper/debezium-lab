package br.gov.mt.pjc.debeziumlab.features.outbox.enums;

import lombok.Getter;

@Getter
public enum DestinoEventoEnum {
    PUBLICADO("O pedido foi commitado e o evento publicado direto no Kafka. Funcionou, mas só porque nada caiu entre as duas escritas."),
    PERDIDO("O pedido foi commitado no banco, mas o processo caiu antes do Produce: o evento nunca existirá. Nenhum consumidor saberá deste pedido."),
    VIA_CDC("A linha da outbox foi commitada na mesma transação do pedido e já está no WAL: o conector lab-outbox publica o evento, "
            + "mesmo que o processo caia logo depois do COMMIT."),
    NENHUM("ROLLBACK: nem o pedido nem a linha da outbox existem, e o WAL não tem o que publicar. Banco e eventos continuam coerentes.");

    private final String explicacao;

    DestinoEventoEnum(String explicacao) {
        this.explicacao = explicacao;
    }
}
