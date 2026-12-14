// Tipos do contrato da API do lab: espelho do docs/API.md (e dos DTOs do backend).
// O teste de acessibilidade usa respostas gravadas do backend real tipadas com estes tipos,
// o que também segura o contrato.

// ---------------------------------------------------------------------------------------------
// Envelope didático
// ---------------------------------------------------------------------------------------------

/**
 * POSTGRES = SQL via JDBC (psql equivalente); CONNECT = API REST do Kafka Connect; KAFKA = leitura e escrita nos
 * tópicos (kafka-clients); VALKEY = comandos no Valkey (valkey-cli); SERVER = health do Debezium Server.
 */
export type AlvoChamada = 'POSTGRES' | 'CONNECT' | 'KAFKA' | 'VALKEY' | 'SERVER';

export const ALVOS: readonly AlvoChamada[] = ['POSTGRES', 'CONNECT', 'KAFKA', 'VALKEY', 'SERVER'];

export interface Chamada {
  alvo: AlvoChamada;
  /** psql, curl, kafka-*.sh ou valkey-cli no container, ou "# sem equivalente na CLI: ...". */
  cli: string | null;
  /** Comando SQL, verbo HTTP, API do Kafka (Fetch, ListOffsets...), comando do Valkey ou "EVENTO". */
  metodo: string;
  /** loja/clientes, /connectors/lab-loja/status, lab.loja.clientes-0, lab-server.loja.produtos... */
  caminho: string;
  /** Status HTTP, código do Kafka (0 = NONE) ou null (SQL e Valkey). */
  status: number | null;
  duracaoMs: number;
  /** "lab_admin", "anônimo", "consumer lab-leitor", "default"... */
  identidade: string | null;
  /** Metadados relevantes; os recebidos começam com "← ". */
  cabecalhos: string[];
  corpo: string | null;
  resposta: string | null;
  erro: string | null;
}

export interface Resultado<T> {
  dados: T;
  chamadas: Chamada[];
  duracaoMs: number;
}

export interface Erro {
  status: number;
  mensagem: string;
  chamadas: Chamada[];
}

// ---------------------------------------------------------------------------------------------
// Tipos comuns
// ---------------------------------------------------------------------------------------------

export type SituacaoPasso = 'CRIADO' | 'JA_EXISTIA' | 'ATUALIZADO';
export type EstadoConector =
  'RUNNING' | 'PAUSED' | 'STOPPED' | 'FAILED' | 'UNASSIGNED' | 'RESTARTING';
export type Op = 'c' | 'u' | 'd' | 'r' | 't' | 'm';
export type Formato = 'ENVELOPE' | 'PLANO' | 'OUTBOX' | 'TOMBSTONE';

export interface Tabela {
  colunas: string[];
  linhas: Record<string, unknown>[];
  linhasAfetadas: number | null;
  truncado: boolean;
  avisos: string[];
}

export interface Slot {
  nome: string;
  plugin: string;
  ativo: boolean;
  pidAtivo: number | null;
  restartLsn: string | null;
  confirmadoLsn: string | null;
  walRetidoBytes: number;
  walRetido: string;
  walStatus: string | null;
  dono: string;
}

export interface TarefaConector {
  id: number;
  estado: EstadoConector;
  trace: string | null;
}

export interface ConectorResumo {
  nome: string;
  estado: EstadoConector | null;
  tarefas: TarefaConector[];
  tipo: string;
  slot: string | null;
  topicoPrefixo: string | null;
}

export interface FonteEvento {
  conector: string | null;
  lsn: number | null;
  lsnTexto: string | null;
  txId: number | null;
  schema: string | null;
  tabela: string | null;
  snapshot: string | null;
  tsMs: number | null;
}

export interface EventoCdc {
  id: string;
  topico: string;
  particao: number;
  offset: number;
  timestamp: string;
  formato: Formato;
  chave: unknown;
  op: Op | null;
  before: Record<string, unknown> | null;
  after: Record<string, unknown> | null;
  source: FonteEvento | null;
  tsMs: number | null;
  headers: Record<string, string>;
  bytes: number;
  schemas: boolean;
  cru: string | null;
  chamada: Chamada | null;
}

export interface Remocao {
  nome: string;
  removido: boolean;
}

export interface Cliente {
  id: number;
  nome: string;
  email: string;
  cidade: string;
  criadoEm: string;
}

export interface Produto {
  id: number;
  sku: string;
  nome: string;
  preco: string;
  estoque: number;
}

// ---------------------------------------------------------------------------------------------
// Sistema (módulo 1)
// ---------------------------------------------------------------------------------------------

export type EstadoSaude = 'ATIVO' | 'DEGRADADO' | 'INDISPONIVEL';

export interface Saude {
  estado: EstadoSaude;
  versao: string | null;
  latenciaMs: number;
  detalhe: string;
}

export interface Componente {
  nome: string;
  estado: 'ATIVO' | 'INDISPONIVEL';
  detalhe: string;
}

export interface Plugin {
  classe: string;
  tipo: string;
  versao: string;
}

export interface Publication {
  nome: string;
  tabelas: string[];
}

export interface TopicoCdc {
  nome: string;
  mensagens: number;
  origem: string;
}

export interface Status {
  versaoDebezium: string | null;
  versaoConnect: string | null;
  versaoPostgres: string;
  walLevel: string;
  lsnAtual: string;
  componentes: Componente[];
  plugins: Plugin[];
  conectores: ConectorResumo[];
  slots: Slot[];
  publications: Publication[];
  topicos: TopicoCdc[];
}

export interface PassoPreparacao {
  descricao: string;
  situacao: SituacaoPasso;
}

export interface Preparacao {
  passos: PassoPreparacao[];
}

export interface Endereco {
  nome: string;
  url: string;
}

export interface UsuarioBanco {
  usuario: string;
  senha: string;
  papel: string;
}

export interface Credenciais {
  enderecos: Endereco[];
  usuarios: UsuarioBanco[];
  comandos: string[];
  observacao: string;
}

// ---------------------------------------------------------------------------------------------
// WAL (módulo 2)
// ---------------------------------------------------------------------------------------------

export interface EstadoWal {
  walLevel: string;
  lsnAtual: string;
  lsnAtualNumero: number;
  segmentoAtual: string;
  slots: Slot[];
  espiaoExiste: boolean;
}

export interface MudancaWal {
  lsn: string;
  xid: number | null;
  dados: string;
}

export interface LeituraWal {
  modo: 'PEEK' | 'GET';
  mudancas: MudancaWal[];
  confirmadoAntes: string | null;
  confirmadoDepois: string | null;
}

// ---------------------------------------------------------------------------------------------
// Conectores (módulo 3)
// ---------------------------------------------------------------------------------------------

export interface CampoConfig {
  chave: string;
  valor: string;
  explicacao: string | null;
}

export interface DetalheConector {
  resumo: ConectorResumo;
  config: CampoConfig[];
  topicos: string[];
}

export interface OffsetsConector {
  offsets: { particao: unknown; offset: unknown }[];
  lsn: string | null;
  lsnNumero: number | null;
  slot: string | null;
  slotConfirmado: string | null;
}

// ---------------------------------------------------------------------------------------------
// Eventos (módulo 4)
// ---------------------------------------------------------------------------------------------

export type ModoIdentidade = 'DEFAULT' | 'FULL' | 'NOTHING' | 'INDEX';

export interface IdentidadeReplica {
  tabela: string;
  modo: ModoIdentidade;
}

export type OperacaoLote = 'ALTERAR_PRODUTOS' | 'INSERIR_CLIENTES';

export interface Lote {
  operacao: OperacaoLote;
  quantidade: number;
  tabela: string;
  topico: string;
  ids: number[];
  lsnInicial: string;
  lsnInicialNumero: number;
  lsnFinal: string;
  lsnFinalNumero: number;
}

// ---------------------------------------------------------------------------------------------
// Snapshot (módulo 5)
// ---------------------------------------------------------------------------------------------

export interface ModoSnapshot {
  modo: string;
  descricao: string;
}

export interface Sinal {
  id: string;
  tipo: string;
  dados: string;
}

export interface EstadoSnapshot {
  modoConfigurado: string | null;
  modos: ModoSnapshot[];
  sinais: Sinal[];
  tabelas: { tabela: string; linhas: number }[];
}

export interface SinalSnapshot {
  sinalId: string;
  tabela: string;
  alteracoes: number;
  lsnInicial: string;
}

export interface Divergencia {
  chave: string;
  banco: Record<string, unknown>;
  topico: Record<string, unknown> | null;
}

export interface AnaliseTopico {
  topico: string;
  tabela: string;
  eventosLidos: number;
  porOp: Record<string, number>;
  incrementais: number;
  chaves: number;
  linhasNoBanco: number;
  divergencias: Divergencia[];
  consistente: boolean;
}

// ---------------------------------------------------------------------------------------------
// Transformações (módulo 6)
// ---------------------------------------------------------------------------------------------

export interface Smt {
  nome: string;
  tipo: string;
  descricao: string;
}

export interface EstadoTransformacao {
  conector: ConectorResumo | null;
  mascararEmail: boolean;
  schemasJson: boolean;
  smts: Smt[];
  topicoOriginal: string;
  topicoTransformado: string;
}

export interface ComparacaoSmt {
  clienteId: number;
  original: EventoCdc | null;
  transformado: EventoCdc | null;
  bytesOriginal: number;
  bytesTransformado: number;
}

// ---------------------------------------------------------------------------------------------
// Outbox (módulo 7)
// ---------------------------------------------------------------------------------------------

export type ModoPedido = 'DUAL_WRITE' | 'OUTBOX';
export type DestinoEvento = 'PUBLICADO' | 'PERDIDO' | 'VIA_CDC' | 'NENHUM';

export interface PedidoResumo {
  id: number;
  clienteId: number;
  total: string;
  criadoEm: string;
  eventos: number;
}

export interface EstadoOutbox {
  topico: string;
  linhasOutbox: number;
  eventosNoTopico: number;
  pedidos: PedidoResumo[];
  pedidosSemEvento: number[];
}

export interface ResultadoPedido {
  modo: ModoPedido;
  pedidoId: number;
  pedidoNoBanco: boolean;
  destinoEvento: DestinoEvento;
  explicacao: string;
}

// ---------------------------------------------------------------------------------------------
// Schema (módulo 8)
// ---------------------------------------------------------------------------------------------

export type AcaoSchema = 'ADICIONAR_TELEFONE' | 'REMOVER_TELEFONE' | 'ALTERAR_TIPO_TELEFONE';

export interface Coluna {
  nome: string;
  tipo: string;
  nulo: boolean;
}

export interface EstadoSchema {
  colunas: Coluna[];
  temTelefone: boolean;
  ultimoEvento: EventoCdc | null;
  camposNoUltimoEvento: string[];
}

export interface BuscaDdl {
  topicos: string[];
  eventosLidos: number;
  eventosDdl: number;
  explicacao: string;
}

// ---------------------------------------------------------------------------------------------
// Debezium Server (módulo 9)
// ---------------------------------------------------------------------------------------------

export interface EstadoServer {
  saude: { estado: 'UP' | 'DOWN' | 'INDISPONIVEL'; checks: { nome: string; estado: string }[] };
  streams: {
    chave: string;
    tamanho: number;
    primeiroId: string | null;
    ultimoId: string | null;
    grupos: number;
  }[];
  offsets: { campo: string; valor: string }[];
}

export interface EntradaStream {
  id: string;
  instante: string;
  chave: string | null;
  valor: string | null;
  op: Op | null;
  bytes: number;
  campos: string[];
}

export interface ComparacaoServer {
  produtoId: number;
  kafka: EventoCdc | null;
  valkey: EntradaStream | null;
  bytesKafka: number;
  bytesValkey: number;
}

// ---------------------------------------------------------------------------------------------
// Falhas (módulo 10)
// ---------------------------------------------------------------------------------------------

export interface EstadoFalhas {
  lsnAtual: string;
  slots: Slot[];
  connectDisponivel: boolean;
  conectores: ConectorResumo[];
  heartbeatMs: number;
  maxSlotWalKeepSize: string;
  amostradoEm: string;
}

export interface Conferencia {
  topico: string;
  lsnInicial: number;
  lsnFinal: number;
  eventosNoIntervalo: number;
  unicos: number;
  duplicados: number;
  exemplos: { chave: string; lsn: number; vezes: number }[];
}

// ---------------------------------------------------------------------------------------------
// Console (módulo 11)
// ---------------------------------------------------------------------------------------------

export interface Bloqueio {
  alvo: AlvoChamada;
  regra: string;
  motivo: string;
  alternativa: string;
}

export interface RespostaConnect {
  status: number;
  corpo: string;
  json: boolean;
}

export interface RespostaSql {
  tabela: Tabela;
}
