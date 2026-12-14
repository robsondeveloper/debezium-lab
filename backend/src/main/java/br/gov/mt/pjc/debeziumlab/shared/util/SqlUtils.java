package br.gov.mt.pjc.debeziumlab.shared.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ferramentas de texto SQL. O lab monta o SQL com literais escapados (em vez de PreparedStatement) de
 * propósito: o terminal mostra exatamente o comando que chegou ao servidor, e a CLI equivalente reproduz o
 * mesmo efeito. Toda entrada do usuário passa por {@link #literal(String)} ou é validada antes.
 */
public final class SqlUtils {

    private static final Pattern IDENTIFICADOR = Pattern.compile("^[a-z_][a-z0-9_]{0,62}$");
    private static final Pattern TABELA = Pattern.compile(
            "(?i)\\b(?:FROM|INTO|UPDATE|TABLE|ON|JOIN|VACUUM(?:\\s*\\([^)]*\\))?|ANALYZE)\\s+(?:ONLY\\s+|IF\\s+(?:NOT\\s+)?EXISTS\\s+)?(?:(?:public|loja|pg_catalog)\\.)?\"?([a-z_][a-z0-9_]*)\"?");

    private SqlUtils() {
    }

    /**
     * Literal de texto padrão SQL: 'O''Brien'. Com standard_conforming_strings = on (padrão desde o
     * Postgres 9.1) a barra invertida não é especial, então dobrar a aspa simples basta.
     */
    public static String literal(String valor) {
        if (valor == null) {
            return "NULL";
        }
        if (valor.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("O texto não pode conter o caractere nulo (\\0)");
        }
        return "'" + valor.replace("'", "''") + "'";
    }

    /** Nome de objeto validado (minúsculas, dígitos e _), para entrar sem aspas no SQL. */
    public static String identificador(String nome) {
        if (nome == null || !IDENTIFICADOR.matcher(nome).matches()) {
            throw new IllegalArgumentException("Nome de objeto inválido: " + nome);
        }
        return nome;
    }

    /** Tabela "principal" do comando, para o caminho da chamada (loja/pedidos). Melhor esforço. */
    public static String tabelaPrincipal(String sql) {
        Matcher m = TABELA.matcher(semComentariosELiterais(sql));
        while (m.find()) {
            String nome = m.group(1).toLowerCase(Locale.ROOT);
            if (!List.of("select", "lateral", "unnest", "generate_series", "jsonb_path_query", "json_table").contains(nome)) {
                return nome;
            }
        }
        return null;
    }

    /**
     * Substitui comentários por espaço e o conteúdo de literais ('...', $$...$$, "...") por vazio. Usado
     * pelas regras de bloqueio do console, para que um texto entre aspas não dispare (nem esconda) uma regra.
     */
    public static String semComentariosELiterais(String sql) {
        StringBuilder saida = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    i++;
                }
                saida.append(' ');
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int fim = sql.indexOf("*/", i + 2);
                i = fim < 0 ? n : fim + 2;
                saida.append(' ');
            } else if (c == '\'') {
                i = fimDoLiteral(sql, i, '\'');
                saida.append("''");
            } else if (c == '"') {
                int fim = fimDoLiteral(sql, i, '"');
                // identificadores entre aspas continuam visíveis (são nomes, não dados)
                saida.append(sql, i, fim);
                i = fim;
            } else if (c == '$') {
                String marca = marcaDolar(sql, i);
                if (marca != null) {
                    int fim = sql.indexOf(marca, i + marca.length());
                    i = fim < 0 ? n : fim + marca.length();
                    saida.append("''");
                } else {
                    saida.append(c);
                    i++;
                }
            } else {
                saida.append(c);
                i++;
            }
        }
        return saida.toString();
    }

    /**
     * Divide um script em comandos pelo ";" de fim de comando, respeitando literais, $$...$$ e comentários.
     * Comentários de linha inteira no começo de cada comando são descartados (ficam no arquivo).
     */
    public static List<String> dividir(String script) {
        List<String> comandos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        int i = 0;
        int n = script.length();
        while (i < n) {
            char c = script.charAt(i);
            if (c == '-' && i + 1 < n && script.charAt(i + 1) == '-') {
                int fim = script.indexOf('\n', i);
                fim = fim < 0 ? n : fim;
                atual.append(script, i, fim);
                i = fim;
            } else if (c == '\'' || c == '"') {
                int fim = fimDoLiteral(script, i, c);
                atual.append(script, i, fim);
                i = fim;
            } else if (c == '$' && marcaDolar(script, i) != null) {
                String marca = marcaDolar(script, i);
                int fim = script.indexOf(marca, i + marca.length());
                fim = fim < 0 ? n : fim + marca.length();
                atual.append(script, i, fim);
                i = fim;
            } else if (c == ';') {
                adicionar(comandos, atual);
                atual.setLength(0);
                i++;
            } else {
                atual.append(c);
                i++;
            }
        }
        adicionar(comandos, atual);
        return comandos;
    }

    private static void adicionar(List<String> comandos, StringBuilder atual) {
        List<String> linhas = new ArrayList<>(List.of(atual.toString().strip().split("\\R")));
        while (!linhas.isEmpty() && (linhas.getFirst().isBlank() || linhas.getFirst().strip().startsWith("--"))) {
            linhas.removeFirst();
        }
        String comando = String.join("\n", linhas).strip();
        if (!comando.isEmpty()) {
            comandos.add(comando);
        }
    }

    private static int fimDoLiteral(String sql, int inicio, char aspa) {
        int i = inicio + 1;
        while (i < sql.length()) {
            if (sql.charAt(i) == aspa) {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == aspa) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        return sql.length();
    }

    /** "$$" ou "$tag$" começando em {@code i}; null se for só um "$" (como em $1). */
    private static String marcaDolar(String sql, int i) {
        int j = i + 1;
        while (j < sql.length() && (Character.isLetterOrDigit(sql.charAt(j)) || sql.charAt(j) == '_')) {
            j++;
        }
        if (j < sql.length() && sql.charAt(j) == '$') {
            String marca = sql.substring(i, j + 1);
            return marca.length() > 2 && Character.isDigit(marca.charAt(1)) ? null : marca;
        }
        return null;
    }
}
