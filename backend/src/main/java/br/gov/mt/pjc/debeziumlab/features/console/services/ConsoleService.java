package br.gov.mt.pjc.debeziumlab.features.console.services;

import br.gov.mt.pjc.debeziumlab.features.console.dtos.BloqueioDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.ConnectRequestDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.RespostaConnectDto;
import br.gov.mt.pjc.debeziumlab.features.console.dtos.RespostaSqlDto;
import br.gov.mt.pjc.debeziumlab.shared.constants.Lab;
import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.http.ConnectClient;
import br.gov.mt.pjc.debeziumlab.shared.http.Requisicao;
import br.gov.mt.pjc.debeziumlab.shared.http.RespostaHttp;
import br.gov.mt.pjc.debeziumlab.shared.postgres.ExecutorSql;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.SqlUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Módulo 11: API REST do Connect e SQL livres, com uma lista de bloqueio do que estragaria o lab (ou o ambiente) de
 * forma difícil de desfazer. Cada bloqueio diz o motivo e a alternativa.
 */
@ApplicationScoped
public class ConsoleService {

    public static final int LIMITE_LINHAS = 200;

    public static final List<BloqueioDto> BLOQUEIOS = List.of(
            new BloqueioDto(ChamadaDto.ALVO_CONNECT, "DELETE /connectors/<fora de lab->", "Só os conectores do lab podem ser apagados pelo console",
                    "Apague os conectores lab-* (Recriar na tela Início os registra de novo)"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "DROP DATABASE", "Apagaria o banco do lab (ou outro) inteiro",
                    "docker compose down -v e docker compose up -d recriam tudo do zero"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "ALTER SYSTEM", "Muda o postgresql.auto.conf e sobrevive a restarts, escondido da config versionada",
                    "Edite postgres/postgresql.conf e rode docker compose restart postgres"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "pg_drop_replication_slot fora de lab_ (e lab_server)",
                    "O slot lab_server é do Debezium Server: apagá-lo perde a posição e o servidor refaz o snapshot",
                    "Apague só slots lab_* dos conectores (ou use Recriar na tela Início)"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "DROP ROLE", "Os conectores e o backend dependem de lab_cdc e lab_admin",
                    "Crie um papel novo para experimentar (CREATE ROLE ...)"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "pg_terminate_backend", "Derruba conexões de outros (inclusive o walsender dos conectores)",
                    "Pause ou pare o conector na tela Conectores"),
            new BloqueioDto(ChamadaDto.ALVO_POSTGRES, "COPY ... PROGRAM", "Executa comandos do sistema operacional dentro do container do banco",
                    "COPY ... TO STDOUT ou um SELECT"));

    private static final Pattern DELETE_CONECTOR = Pattern.compile("^/connectors/([^/?]+)/?(\\?.*)?$");
    private static final Pattern DROP_SLOT = Pattern.compile("pg_drop_replication_slot\\s*\\(\\s*'([^']*)'", Pattern.CASE_INSENSITIVE);

    @Inject
    ConnectClient connect;

    @Inject
    ExecutorSql sql;

    public RespostaConnectDto connect(ConnectRequestDto pedido) {
        String metodo = pedido.metodo().toUpperCase(Locale.ROOT);
        if ("DELETE".equals(metodo)) {
            Matcher m = DELETE_CONECTOR.matcher(pedido.caminho());
            if (m.matches() && !m.group(1).startsWith(Lab.PREFIXO_CONECTOR)) {
                throw new ConsoleBloqueadoException("Bloqueado: o console só apaga conectores do lab (prefixo lab-). " + BLOQUEIOS.getFirst().alternativa());
            }
        }
        Requisicao requisicao = Requisicao.de(metodo, pedido.caminho()).aceitarTodos();
        if (pedido.corpo() != null && !pedido.corpo().isBlank()) {
            requisicao.texto(pedido.corpo(), "application/json");
        }
        RespostaHttp resposta = connect.executar(requisicao);
        return new RespostaConnectDto(resposta.getStatus(), MascaraUtils.truncar(MascaraUtils.mascararTexto(resposta.getTexto()), 20000),
                resposta.getJson() != null);
    }

    public RespostaSqlDto sql(String comando) {
        verificar(comando);
        return new RespostaSqlDto(sql.comConexao(sessao -> sql.sessao(sessao.conexao(), null, true).sql(comando, LIMITE_LINHAS)));
    }

    /** Confere a lista de bloqueio no SQL sem comentários e sem literais (um 'DROP DATABASE' dentro de texto passa). */
    static void verificar(String comando) {
        String limpo = SqlUtils.semComentariosELiterais(comando).toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (limpo.contains("DROP DATABASE")) {
            bloquear(1);
        }
        if (limpo.contains("ALTER SYSTEM")) {
            bloquear(2);
        }
        if (limpo.contains("DROP ROLE") || limpo.contains("DROP USER")) {
            bloquear(4);
        }
        if (limpo.contains("PG_TERMINATE_BACKEND")) {
            bloquear(5);
        }
        if (limpo.matches(".*\\bCOPY\\b.*\\bPROGRAM\\b.*")) {
            bloquear(6);
        }
        if (limpo.contains("PG_DROP_REPLICATION_SLOT")) {
            Matcher m = DROP_SLOT.matcher(comando);
            boolean algum = false;
            while (m.find()) {
                algum = true;
                String slot = m.group(1);
                if (!slot.startsWith(Lab.PREFIXO_SLOT) || Lab.SLOT_SERVER.equals(slot)) {
                    bloquear(3);
                }
            }
            if (!algum) {
                bloquear(3);
            }
        }
    }

    private static void bloquear(int indice) {
        BloqueioDto bloqueio = BLOQUEIOS.get(indice);
        throw new ConsoleBloqueadoException("Bloqueado (" + bloqueio.regra() + "): " + bloqueio.motivo() + ". Alternativa: " + bloqueio.alternativa());
    }
}
