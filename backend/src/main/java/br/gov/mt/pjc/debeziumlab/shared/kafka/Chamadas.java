package br.gov.mt.pjc.debeziumlab.shared.kafka;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;

import java.util.List;

/** Monta as chamadas do alvo KAFKA (mascaradas e truncadas). */
public final class Chamadas {

    private Chamadas() {
    }

    public static ChamadaDto kafka(String metodo, String caminho, String cli, String identidade, List<String> cabecalhos,
                                   String corpo, String resposta, Integer status, double duracaoMs, String erro) {
        return new ChamadaDto(ChamadaDto.ALVO_KAFKA, cli, metodo, caminho, status, duracaoMs, identidade,
                cabecalhos == null ? List.of() : List.copyOf(cabecalhos), MascaraUtils.truncar(MascaraUtils.mascararTexto(corpo)),
                MascaraUtils.truncar(MascaraUtils.mascararTexto(resposta)), erro);
    }

}
