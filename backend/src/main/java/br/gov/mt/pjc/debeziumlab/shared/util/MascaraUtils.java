package br.gov.mt.pjc.debeziumlab.shared.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prepara o que vai para o terminal: mascara credenciais e trunca textos longos.
 *
 * <p>O caso central do lab: a API REST do Kafka Connect devolve a config do conector com {@code database.password}
 * EM CLARO. Toda chave que contém {@code password} (e {@code senha}, {@code secret}, {@code token}) é mascarada no
 * JSON, em texto {@code chave=valor}/{@code "chave":"valor"} e no SQL ({@code PASSWORD '...'}).
 *
 * <p>Regra do mascaramento: os 4 primeiros caracteres + {@code ••••}; valores com menos de 8 caracteres viram só
 * {@code ••••}. Corpo e resposta são truncados em {@value #LIMITE_TEXTO} caracteres.
 */
public final class MascaraUtils {

    public static final int LIMITE_TEXTO = 4000;
    private static final int VISIVEIS = 4;
    private static final String PONTOS = "••••";

    /** Nomes de campos sempre escondidos (além de qualquer um que contenha "password"). */
    private static final Set<String> CAMPOS_SENSIVEIS = Set.of("senha", "secret", "segredo", "token", "authorization", "cookie");

    /** Cabeçalhos cujo valor é sempre escondido. */
    private static final Set<String> CABECALHOS_SENSIVEIS = Set.of("cookie", "set-cookie");

    /** password="segredo", "database.password":"segredo" ou password=segredo dentro de um texto. */
    private static final Pattern EM_TEXTO = Pattern.compile(
            "(?i)([a-z.]*password|senha|secret|token)(\"?\\s*[:=]\\s*\"?)([^\"\\s,;}&']+)");
    /** PASSWORD 'segredo' (CREATE ROLE, ALTER ROLE). */
    private static final Pattern SENHA_SQL = Pattern.compile("(?i)(\\bPASSWORD\\s+')((?:[^']|'')*)(')");

    private MascaraUtils() {
    }

    /** "lab_cdc_senha" → "lab_••••"; valores curtos (menos de 8 caracteres) → "••••". */
    public static String mascarar(String valor) {
        if (valor == null || valor.isEmpty()) {
            return valor;
        }
        if (valor.length() < VISIVEIS * 2) {
            return PONTOS;
        }
        return valor.substring(0, VISIVEIS) + PONTOS;
    }

    /** true para {@code database.password}, {@code password}, {@code senha}, {@code token}... */
    public static boolean sensivel(String chave) {
        if (chave == null) {
            return false;
        }
        String minusculo = chave.toLowerCase(Locale.ROOT);
        return minusculo.contains("password") || CAMPOS_SENSIVEIS.contains(minusculo);
    }

    /** Mascara credenciais que aparecem em texto livre (JSON em texto, properties); o resto fica como está. */
    public static String mascararTexto(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        Matcher m = EM_TEXTO.matcher(texto);
        StringBuilder saida = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(saida, Matcher.quoteReplacement(m.group(1) + m.group(2) + mascarar(m.group(3))));
        }
        m.appendTail(saida);
        return saida.toString();
    }

    /** SQL com as senhas mascaradas ({@code PASSWORD '...'}). */
    public static String mascararSql(String sql) {
        if (sql == null) {
            return null;
        }
        Matcher m = SENHA_SQL.matcher(sql);
        StringBuilder saida = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(saida, Matcher.quoteReplacement(m.group(1) + mascarar(m.group(2)) + m.group(3)));
        }
        m.appendTail(saida);
        return saida.toString();
    }

    /** "Bearer eyJhbGciOi..." → "Bearer eyJh••••". */
    public static String mascararAuthorization(String valor) {
        if (valor == null) {
            return null;
        }
        int espaco = valor.indexOf(' ');
        return espaco > 0 ? valor.substring(0, espaco + 1) + mascarar(valor.substring(espaco + 1)) : mascarar(valor);
    }

    /** Cabeçalho para exibição: Authorization e cookies mascarados. */
    public static String mascararCabecalho(String nome, String valor) {
        String minusculo = nome.toLowerCase(Locale.ROOT);
        if (minusculo.equals("authorization")) {
            return mascararAuthorization(valor);
        }
        if (CABECALHOS_SENSIVEIS.contains(minusculo)) {
            return mascarar(valor);
        }
        return valor;
    }

    /** Cópia do JSON com campos sensíveis mascarados (o original não é alterado). */
    public static JsonNode mascarar(JsonNode no) {
        if (no == null || no.isMissingNode()) {
            return no;
        }
        JsonNode copia = no.deepCopy();
        mascararNo(copia);
        return copia;
    }

    private static void mascararNo(JsonNode no) {
        if (no instanceof ObjectNode objeto) {
            List<String> nomes = new ArrayList<>(objeto.propertyNames());
            for (String nome : nomes) {
                JsonNode valor = objeto.get(nome);
                if (sensivel(nome) && valor.isString()) {
                    objeto.put(nome, mascarar(valor.asString()));
                } else if (sensivel(nome) && !valor.isNull() && !valor.isContainer()) {
                    objeto.put(nome, PONTOS);
                } else {
                    mascararNo(valor);
                }
            }
        } else if (no instanceof ArrayNode lista) {
            for (JsonNode item : lista.values()) {
                mascararNo(item);
            }
        }
    }

    /** true para conteúdo que vale mostrar como texto (texto, JSON, XML). */
    public static boolean textual(String tipoConteudo) {
        if (tipoConteudo == null) {
            return false;
        }
        String tipo = tipoConteudo.toLowerCase(Locale.ROOT);
        return tipo.startsWith("text/") || tipo.contains("json") || tipo.contains("xml") || tipo.contains("x-www-form-urlencoded");
    }

    /** "(binário: 1234 bytes, application/octet-stream)". */
    public static String resumoBinario(long bytes, String tipoConteudo) {
        return "(binário: " + bytes + " bytes" + (tipoConteudo == null || tipoConteudo.isBlank() ? "" : ", " + tipoConteudo) + ")";
    }

    /** Trunca em {@value #LIMITE_TEXTO} caracteres, com o sufixo "… (+N caracteres)". */
    public static String truncar(String texto) {
        return truncar(texto, LIMITE_TEXTO);
    }

    public static String truncar(String texto, int limite) {
        if (texto == null || texto.length() <= limite) {
            return texto;
        }
        return texto.substring(0, limite) + "… (+" + (texto.length() - limite) + " caracteres)";
    }
}
