package br.gov.mt.pjc.debeziumlab.shared.valkey;

import br.gov.mt.pjc.debeziumlab.shared.dtos.ChamadaDto;
import br.gov.mt.pjc.debeziumlab.shared.terminal.RegistroChamadas;
import br.gov.mt.pjc.debeziumlab.shared.util.CliUtils;
import br.gov.mt.pjc.debeziumlab.shared.util.MascaraUtils;
import io.quarkus.redis.datasource.RedisDataSource;
import io.vertx.redis.client.Response;
import io.vertx.redis.client.ResponseType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ponto único de instrumentação do Valkey: cada comando RESP vai cru pelo {@code RedisDataSource.execute} (como no
 * {@code valkey-cli}) e vira uma chamada VALKEY com o comando equivalente no container. A resposta é convertida em
 * objetos Java simples (String, Long, List, Map).
 */
@ApplicationScoped
public class ValkeyInstrumentado {

    @Inject
    RedisDataSource redis;

    @Inject
    RegistroChamadas registro;

    /** Executa e registra. O {@code resumo} descreve a resposta no terminal ("10 entradas"). */
    public Object executar(String comando, String... argumentos) {
        return executar(true, comando, argumentos);
    }

    /** Sem registrar (badge de saúde). */
    public Object silencioso(String comando, String... argumentos) {
        return executar(false, comando, argumentos);
    }

    private Object executar(boolean registrar, String comando, String... argumentos) {
        String[] partes = comando.split(" ");
        String[] args = new String[partes.length - 1 + argumentos.length];
        System.arraycopy(partes, 1, args, 0, partes.length - 1);
        System.arraycopy(argumentos, 0, args, partes.length - 1, argumentos.length);
        String[] cli = new String[args.length + 1];
        cli[0] = partes[0];
        System.arraycopy(args, 0, cli, 1, args.length);
        // Nome do comando no terminal: "XREVRANGE", "HGETALL"... e com o subcomando quando houver ("XINFO STREAM")
        String metodo = partes[0] + (("XINFO".equals(partes[0]) || "CONFIG".equals(partes[0])) && args.length > 0 ? " " + args[0] : "");
        String caminho = argumentos.length > 0 ? argumentos[0] : (args.length > 0 ? args[args.length - 1] : "");
        long inicio = System.nanoTime();
        try {
            Response resposta = redis.execute(partes[0], args);
            Object valor = paraJava(resposta);
            if (registrar && RegistroChamadas.ativo()) {
                registro.registrar(new ChamadaDto(ChamadaDto.ALVO_VALKEY, CliUtils.valkey(cli), metodo, caminho, null,
                        RegistroChamadas.duracaoMs(inicio), "default", List.of(), null, MascaraUtils.truncar(resumo(valor)), null));
            }
            return valor;
        } catch (RuntimeException e) {
            if (registrar && RegistroChamadas.ativo()) {
                registro.registrar(new ChamadaDto(ChamadaDto.ALVO_VALKEY, CliUtils.valkey(cli), metodo, caminho, null,
                        RegistroChamadas.duracaoMs(inicio), "default", List.of(), null, null, e.getMessage()));
            }
            throw new ValkeyIndisponivelException(comando, e);
        }
    }

    /** Converte a resposta RESP2/RESP3 em String, Long, Double, Boolean, List ou Map (null para nil). */
    static Object paraJava(Response resposta) {
        if (resposta == null || resposta.type() == null) {
            return null;
        }
        ResponseType tipo = resposta.type();
        return switch (tipo) {
            case NUMBER -> resposta.toLong();
            case BOOLEAN -> resposta.toBoolean();
            case BULK, SIMPLE -> resposta.toString();
            case MULTI -> {
                if (resposta.isMap()) {
                    Map<String, Object> mapa = new LinkedHashMap<>();
                    for (String chave : resposta.getKeys()) {
                        mapa.put(chave, paraJava(resposta.get(chave)));
                    }
                    yield mapa;
                }
                List<Object> lista = new ArrayList<>();
                for (Response item : resposta) {
                    lista.add(paraJava(item));
                }
                yield lista;
            }
            default -> resposta.toString();
        };
    }

    /** Resposta de HGETALL/XINFO como mapa: já vem mapa no RESP3; no RESP2 vem uma lista [campo, valor, campo, valor...]. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> mapa(Object valor) {
        if (valor instanceof Map<?, ?> mapa) {
            return (Map<String, Object>) mapa;
        }
        Map<String, Object> resultado = new LinkedHashMap<>();
        if (valor instanceof List<?> lista) {
            for (int i = 0; i + 1 < lista.size(); i += 2) {
                resultado.put(String.valueOf(lista.get(i)), lista.get(i + 1));
            }
        }
        return resultado;
    }

    /** "10 entradas", "52", "OK"... para o campo resposta do terminal. */
    static String resumo(Object valor) {
        if (valor == null) {
            return "(nil)";
        }
        if (valor instanceof List<?> lista) {
            return lista.size() + (lista.size() == 1 ? " item" : " itens");
        }
        if (valor instanceof Map<?, ?> mapa) {
            StringBuilder texto = new StringBuilder();
            mapa.forEach((chave, item) -> {
                if (!(item instanceof List<?>) && !(item instanceof Map<?, ?>)) {
                    texto.append(texto.isEmpty() ? "" : "\n").append(chave).append(": ").append(item);
                }
            });
            return texto.toString();
        }
        return valor.toString();
    }
}
