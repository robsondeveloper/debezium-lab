package br.gov.mt.pjc.debeziumlab.features.transformacoes.services;

import br.gov.mt.pjc.debeziumlab.features.conectores.dtos.ConectorResumoDto;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConectoresService;
import br.gov.mt.pjc.debeziumlab.features.conectores.services.ConfigsConectores;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.ComparacaoSmtDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.EstadoTransformacaoDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.SmtDto;
import br.gov.mt.pjc.debeziumlab.features.transformacoes.dtos.TransformacaoRequestDto;
import br.gov.mt.pjc.debeziumlab.shared.cdc.ConsumidorCdc;
import br.gov.mt.pjc.debeziumlab.shared.cdc.EventoCdcDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Módulo 6: SMTs no conector lab-transformado e a comparação com o envelope do lab-loja. */
@ApplicationScoped
public class TransformacoesService {

    public static final List<SmtDto> SMTS = List.of(
            new SmtDto("unwrap", "io.debezium.transforms.ExtractNewRecordState",
                    "Achata o envelope: o valor vira só o after, com __op e __source_ts_ms (add.fields=op,source.ts_ms)"),
            new SmtDto("semTombstone", "org.apache.kafka.connect.transforms.Filter",
                    "Descarta os tombstones (predicate RecordIsTombstone): o tópico não terá registros de valor nulo"),
            new SmtDto("rota", "org.apache.kafka.connect.transforms.RegexRouter",
                    "Renomeia o tópico: lab-transformado.loja.(.*) → lab-transformado.$1"));

    private static final String[] CIDADES = {"Cuiabá", "Várzea Grande", "Rondonópolis", "Sinop", "Barra do Garças", "Primavera do Leste"};

    @ConfigProperty(name = "lab.espera-evento")
    Duration espera;

    @Inject
    ConnectClient connect;

    @Inject
    ConectoresService conectores;

    @Inject
    ConfigsConectores configs;

    @Inject
    ExecutorSql sql;

    @Inject
    ConsumidorCdc consumidor;

    @Inject
    RegistroChamadas registro;

    public EstadoTransformacaoDto estado() {
        JsonNode config = connect.getOuNulo("/connectors/" + Lab.CONECTOR_TRANSFORMADO + "/config");
        ConectorResumoDto resumo = null;
        boolean mascarar = false;
        boolean schemas = true;
        if (config != null) {
            resumo = ConectoresService.resumo(Lab.CONECTOR_TRANSFORMADO, config, connect.get("/connectors/" + Lab.CONECTOR_TRANSFORMADO + "/status"));
            mascarar = JsonUtils.texto(config, ConfigsConectores.CAMPO_MASCARA) != null;
            schemas = !"false".equals(JsonUtils.texto(config, ConfigsConectores.CAMPO_SCHEMAS));
        }
        return new EstadoTransformacaoDto(resumo, mascarar, schemas, SMTS, Lab.TOPICO_CLIENTES, Lab.TOPICO_TRANSFORMADO);
    }

    /** PUT /connectors/lab-transformado/config: o Connect reinicia a tarefa com a config nova. */
    public EstadoTransformacaoDto alterar(TransformacaoRequestDto pedido) {
        connect.enviar("PUT", "/connectors/" + Lab.CONECTOR_TRANSFORMADO + "/config",
                configs.transformado(pedido.mascararEmail(), pedido.schemasJson()));
        conectores.aguardarEstado(Lab.CONECTOR_TRANSFORMADO, "RUNNING");
        return estado();
    }

    /** UPDATE no cliente e espera o evento nos dois tópicos. */
    public ComparacaoSmtDto comparar(Integer clienteId) {
        int id = clienteId != null ? clienteId : sortear();
        String chave = String.valueOf(id);
        CompletableFuture<EventoCdcDto> original = consumidor.esperar(Lab.TOPICO_CLIENTES,
                e -> EventoCdcDto.ENVELOPE.equals(e.formato()) && "u".equals(e.op()) && chave.equals(e.idChave()), espera);
        CompletableFuture<EventoCdcDto> transformado = consumidor.esperar(Lab.TOPICO_TRANSFORMADO,
                e -> chave.equals(e.idChave()) && e.after() != null, espera);
        String cidade = CIDADES[(int) (System.nanoTime() % CIDADES.length + CIDADES.length) % CIDADES.length];
        Map<String, Object> linha = sql.consultar("UPDATE loja.clientes SET cidade = CASE WHEN cidade = '" + cidade + "' THEN 'Chapada dos Guimarães' ELSE '"
                + cidade + "' END WHERE id = " + id + " RETURNING id").linhas().stream().findFirst().orElse(null);
        if (linha == null) {
            original.complete(null);
            transformado.complete(null);
            throw new NaoEncontradoException("O cliente " + id + " não existe em loja.clientes.");
        }
        EventoCdcDto eventoOriginal = original.join();
        EventoCdcDto eventoTransformado = transformado.join();
        registrar(eventoOriginal);
        registrar(eventoTransformado);
        return new ComparacaoSmtDto(id, eventoOriginal, eventoTransformado, eventoOriginal == null ? 0 : eventoOriginal.bytes(),
                eventoTransformado == null ? 0 : eventoTransformado.bytes());
    }

    private void registrar(EventoCdcDto evento) {
        if (evento != null && evento.chamada() != null) {
            registro.registrar(evento.chamada());
        }
    }

    private int sortear() {
        List<Map<String, Object>> linhas = sql.consultar("SELECT id FROM loja.clientes ORDER BY random() LIMIT 1").linhas();
        if (linhas.isEmpty()) {
            throw new NaoEncontradoException("loja.clientes está vazia: insira um cliente no módulo 4.");
        }
        return ((Number) linhas.getFirst().get("id")).intValue();
    }
}
