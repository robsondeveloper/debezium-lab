package br.gov.mt.pjc.debeziumlab.features.outbox.services;

import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.EstadoOutboxDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.PedidoRequestDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.PedidoResumoDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.dtos.ResultadoPedidoDto;
import br.gov.mt.pjc.debeziumlab.features.outbox.enums.DestinoEventoEnum;
import br.gov.mt.pjc.debeziumlab.features.outbox.enums.ModoPedidoEnum;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.kafka.KafkaLab;
import br.gov.mt.pjc.debeziumlab.shared.kafka.LeitorTopicos;
import br.gov.mt.pjc.debeziumlab.shared.kafka.ProdutorInstrumentado;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.postgres.SessaoSql;
import br.gov.mt.pjc.debeziumlab.shared.terminal.NaoEncontradoException;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.JsonUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils.literal;

/** Módulo 7: o problema do dual write e o padrão outbox com o EventRouter. */
@ApplicationScoped
public class OutboxService {

    @Inject
    ExecutorSql sql;

    @Inject
    KafkaLab kafka;

    @Inject
    LeitorTopicos leitor;

    public EstadoOutboxDto estado() {
        Map<String, Integer> eventosPorPedido = new HashMap<>();
        List<ConsumerRecord<String, String>> registros = leitor.lerTudo(Lab.TOPICO_OUTBOX);
        for (ConsumerRecord<String, String> registro : registros) {
            if (registro.key() != null) {
                eventosPorPedido.merge(registro.key().replace("\"", ""), 1, Integer::sum);
            }
        }
        return sql.comConexao(sessao -> {
            long linhasOutbox = sessao.sql("SELECT count(*) FROM " + Lab.OUTBOX).numero();
            List<PedidoResumoDto> pedidos = sessao.sql("SELECT id, cliente_id, total, criado_em FROM " + Lab.PEDIDOS + " ORDER BY id DESC LIMIT 15")
                    .linhas().stream().map(l -> new PedidoResumoDto(((Number) l.get("id")).intValue(), ((Number) l.get("cliente_id")).intValue(),
                            String.valueOf(l.get("total")), String.valueOf(l.get("criado_em")),
                            eventosPorPedido.getOrDefault(String.valueOf(l.get("id")), 0))).toList();
            List<Integer> semEvento = sessao.sql("SELECT id FROM " + Lab.PEDIDOS + " ORDER BY id").linhas().stream()
                    .map(l -> ((Number) l.get("id")).intValue()).filter(id -> !eventosPorPedido.containsKey(String.valueOf(id))).toList();
            return new EstadoOutboxDto(Lab.TOPICO_OUTBOX, linhasOutbox, registros.size(), pedidos, semEvento);
        });
    }

    public ResultadoPedidoDto criar(PedidoRequestDto pedido) {
        return pedido.modo() == ModoPedidoEnum.OUTBOX ? outbox(pedido) : dualWrite(pedido);
    }

    /** BEGIN; INSERT pedido e itens; COMMIT; Produce direto no tópico (se o processo não "cair" antes). */
    private ResultadoPedidoDto dualWrite(PedidoRequestDto pedido) {
        Map<String, Object> criado = sql.comConexao(sessao -> {
            sessao.sql("BEGIN");
            Map<String, Object> dados = inserirPedido(sessao);
            sessao.sql(pedido.rollback() ? "ROLLBACK" : "COMMIT");
            return dados;
        });
        int id = (int) criado.get("id");
        if (pedido.rollback()) {
            return resultado(pedido, id, false, DestinoEventoEnum.NENHUM);
        }
        if (pedido.falharAntesDePublicar()) {
            return resultado(pedido, id, true, DestinoEventoEnum.PERDIDO);
        }
        String valor = String.valueOf(criado.get("payload"));
        ProducerRecord<String, String> registro = new ProducerRecord<>(Lab.TOPICO_OUTBOX, String.valueOf(id), valor);
        registro.headers().add("origem", "dual-write".getBytes(StandardCharsets.UTF_8));
        registro.headers().add("tipoEvento", Lab.EVENTO_PEDIDO_CRIADO.getBytes(StandardCharsets.UTF_8));
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("origem", "dual-write");
        headers.put("tipoEvento", Lab.EVENTO_PEDIDO_CRIADO);
        try (ProdutorInstrumentado produtor = kafka.produtor("dual-write", kafka.destinoRequisicao())) {
            produtor.enviar(registro, CliUtils.produzir(Lab.TOPICO_OUTBOX, String.valueOf(id), valor, headers));
        }
        return resultado(pedido, id, true, DestinoEventoEnum.PUBLICADO);
    }

    /** BEGIN; INSERT pedido, itens e a linha da outbox; COMMIT (ou ROLLBACK). Quem publica é o conector lab-outbox. */
    private ResultadoPedidoDto outbox(PedidoRequestDto pedido) {
        int id = sql.comConexao(sessao -> {
            sessao.sql("BEGIN");
            Map<String, Object> dados = inserirPedido(sessao);
            sessao.sql("INSERT INTO " + Lab.OUTBOX + " (aggregatetype, aggregateid, type, payload) VALUES (" + literal(Lab.AGREGADO_PEDIDO) + ", "
                    + literal(String.valueOf(dados.get("id"))) + ", " + literal(Lab.EVENTO_PEDIDO_CRIADO) + ", "
                    + literal(String.valueOf(dados.get("payload"))) + "::jsonb)");
            sessao.sql(pedido.rollback() ? "ROLLBACK" : "COMMIT");
            return (int) dados.get("id");
        });
        return resultado(pedido, id, !pedido.rollback(), pedido.rollback() ? DestinoEventoEnum.NENHUM : DestinoEventoEnum.VIA_CDC);
    }

    /** Pedido para um cliente sorteado com 1 a 3 itens sorteados; devolve o id e o payload do evento PedidoCriado. */
    private static Map<String, Object> inserirPedido(SessaoSql sessao) {
        List<Map<String, Object>> clientes = sessao.sql("SELECT id FROM " + Lab.CLIENTES + " ORDER BY random() LIMIT 1").linhas();
        if (clientes.isEmpty()) {
            throw new NaoEncontradoException("loja.clientes está vazia: insira um cliente no módulo 4.");
        }
        int clienteId = ((Number) clientes.getFirst().get("id")).intValue();
        int quantidadeItens = 1 + (int) (Math.random() * 3);
        List<Map<String, Object>> produtos = sessao.sql("SELECT id, preco FROM " + Lab.PRODUTOS + " ORDER BY random() LIMIT " + quantidadeItens).linhas();
        BigDecimal total = BigDecimal.ZERO;
        List<int[]> quantidades = new ArrayList<>();
        for (Map<String, Object> produto : produtos) {
            int quantidade = 1 + (int) (Math.random() * 3);
            quantidades.add(new int[]{((Number) produto.get("id")).intValue(), quantidade});
            total = total.add(new BigDecimal(String.valueOf(produto.get("preco"))).multiply(BigDecimal.valueOf(quantidade)));
        }
        int pedidoId = ((Number) sessao.sql("INSERT INTO " + Lab.PEDIDOS + " (cliente_id, status, total) VALUES (" + clienteId + ", 'NOVO', "
                + total.toPlainString() + ") RETURNING id").primeira().get("id")).intValue();
        ObjectNode payload = JsonUtils.objeto();
        payload.put("pedidoId", pedidoId);
        payload.put("clienteId", clienteId);
        payload.put("total", total.toPlainString());
        ArrayNode itens = payload.putArray("itens");
        StringBuilder valores = new StringBuilder();
        for (int i = 0; i < produtos.size(); i++) {
            String preco = String.valueOf(produtos.get(i).get("preco"));
            int[] item = quantidades.get(i);
            valores.append(i == 0 ? "" : ", ").append("(").append(pedidoId).append(", ").append(item[0]).append(", ").append(item[1]).append(", ")
                    .append(preco).append(")");
            ObjectNode no = itens.addObject();
            no.put("produtoId", item[0]);
            no.put("quantidade", item[1]);
            no.put("precoUnitario", preco);
        }
        sessao.sql("INSERT INTO " + Lab.ITENS + " (pedido_id, produto_id, quantidade, preco_unitario) VALUES " + valores);
        Map<String, Object> dados = new HashMap<>();
        dados.put("id", pedidoId);
        dados.put("payload", payload.toString());
        return dados;
    }

    private static ResultadoPedidoDto resultado(PedidoRequestDto pedido, int id, boolean noBanco, DestinoEventoEnum destino) {
        return new ResultadoPedidoDto(pedido.modo().name(), id, noBanco, destino.name(), destino.getExplicacao());
    }
}
