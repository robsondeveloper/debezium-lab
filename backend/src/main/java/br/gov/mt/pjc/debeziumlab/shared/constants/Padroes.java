package br.gov.mt.pjc.debeziumlab.shared.constants;

/** Expressões regulares usadas na validação das entradas. */
public final class Padroes {

    private Padroes() {
    }

    /** Conector que a tela pode controlar: lab-* (minúsculas, números e hífen). */
    public static final String CONECTOR = "^lab-[a-z0-9-]{1,40}$";
    public static final String MENSAGEM_CONECTOR = "Use um conector do lab: lab- seguido de minúsculas, números ou hífen";
    /** Tópico de CDC (lab.* ou lab-transformado.*). */
    public static final String TOPICO_CDC = "^(lab\\.|lab-transformado\\.)[a-z0-9._-]{1,120}$";
    public static final String MENSAGEM_TOPICO_CDC = "Tópico inválido: use um tópico de CDC do lab (lab.* ou lab-transformado.*)";
    /** Lista de tópicos separados por vírgula (filtro do SSE). */
    public static final String LISTA_TOPICOS = "^((lab\\.|lab-transformado\\.)[a-z0-9._-]{1,120})(,(lab\\.|lab-transformado\\.)[a-z0-9._-]{1,120}){0,20}$";
    public static final String MENSAGEM_LISTA_TOPICOS = "Lista de tópicos inválida: nomes lab.* ou lab-transformado.* separados por vírgula";
    /** Chave de stream do Debezium Server no Valkey. */
    public static final String STREAM = "^lab-server\\.[a-z0-9._]{1,80}$";
    public static final String MENSAGEM_STREAM = "Chave inválida: use um stream do Debezium Server (lab-server.*)";
    /** Preço com até 2 casas decimais. */
    public static final String PRECO = "^\\d{1,8}(\\.\\d{1,2})?$";
    public static final String MENSAGEM_PRECO = "Preço inválido: número com até 8 dígitos e 2 casas decimais (ex.: 41.90)";
    /** SKU de produto. */
    public static final String SKU = "^SKU-[A-Z0-9-]{1,30}$";
    public static final String MENSAGEM_SKU = "SKU inválido: SKU- seguido de maiúsculas, números ou hífen (ex.: SKU-CAFE-9)";
    /** Tabela de CDC citada em sinais e análises. */
    public static final String TABELA_CDC = "^loja\\.(clientes|produtos)$";
    public static final String MENSAGEM_TABELA_CDC = "Tabela inválida: loja.clientes ou loja.produtos";
    /** Tabela do domínio (REPLICA IDENTITY). */
    public static final String TABELA_DOMINIO = "^(clientes|produtos|pedidos|itens_pedido)$";
    public static final String MENSAGEM_TABELA_DOMINIO = "Tabela inválida: clientes, produtos, pedidos ou itens_pedido";
    /** Caminho na API do Connect (console). */
    public static final String CAMINHO_CONNECT = "^/[A-Za-z0-9._~%/?&=,:+-]{0,300}$";
    public static final String MENSAGEM_CAMINHO_CONNECT = "Caminho inválido: comece com / (ex.: /connectors/lab-loja/status)";
    /** Verbo HTTP do console. */
    public static final String METODO_HTTP = "^(GET|POST|PUT|PATCH|DELETE)$";
    public static final String MENSAGEM_METODO_HTTP = "Método inválido: GET, POST, PUT, PATCH ou DELETE";
}
