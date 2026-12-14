package br.gov.mt.pjc.debeziumlab.shared.postgres;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.dtos.TabelaDto;

import java.sql.Connection;
import java.util.function.Consumer;

/**
 * Uma conexão em uso. Todo SQL passa por {@link #sql(String)}, que delega ao {@link ExecutorSql} (o único ponto
 * que executa e registra comandos).
 *
 * @param usuario    papel do login, usado no "-U" da CLI equivalente e na identidade da chamada
 * @param interativa true: a CLI equivalente vira o SQL puro, para colar num psql aberto
 * @param coletor    para onde vai cada chamada; null = o RegistroChamadas da requisição atual
 */
public record SessaoSql(ExecutorSql executor, Connection conexao, String usuario, boolean interativa, Consumer<ChamadaDto> coletor) {

    public static final int LIMITE_PADRAO = 200;

    public TabelaDto sql(String sql) {
        return executor.executar(this, sql, LIMITE_PADRAO);
    }

    public TabelaDto sql(String sql, int limiteLinhas) {
        return executor.executar(this, sql, limiteLinhas);
    }
}
