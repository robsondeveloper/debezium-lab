/** Tipo visual de um módulo: corresponde à área do CDC que ele explora. */
export type TipoModulo =
  | 'sistema'
  | 'wal'
  | 'conector'
  | 'evento'
  | 'snapshot'
  | 'smt'
  | 'outbox'
  | 'schema'
  | 'server'
  | 'falha'
  | 'api';

export type GrupoModulo = 'Fundamentos' | 'CDC' | 'Padrões' | 'Operação' | 'Ferramentas';

export interface ModuloLab {
  /** Rota do Angular ('' = início). */
  rota: string;
  titulo: string;
  tipo: TipoModulo;
  /** Endereço que o módulo mais usa (slot, conector, tópico, stream): aparece na navegação. */
  caminho: string;
  /** O que o aluno aprende ali, em uma frase. */
  aprende: string;
  grupo: GrupoModulo;
}

export const ROTULO_TIPO: Record<TipoModulo, string> = {
  sistema: 'SISTEMA',
  wal: 'WAL',
  conector: 'CONECTOR',
  evento: 'EVENTO',
  snapshot: 'SNAPSHOT',
  smt: 'SMT',
  outbox: 'OUTBOX',
  schema: 'SCHEMA',
  server: 'SERVER',
  falha: 'FALHA',
  api: 'API',
};

export const GRUPOS: readonly GrupoModulo[] = [
  'Fundamentos',
  'CDC',
  'Padrões',
  'Operação',
  'Ferramentas',
];

export const MODULOS: readonly ModuloLab[] = [
  {
    rota: '',
    titulo: 'Início e visão geral',
    tipo: 'sistema',
    caminho: 'loja → Connect → Kafka',
    aprende:
      'O pipeline Postgres → Kafka Connect → Kafka e Postgres → Debezium Server → Valkey, com um slot para cada consumidor.',
    grupo: 'Fundamentos',
  },
  {
    rota: 'wal',
    titulo: 'Decodificação lógica por baixo',
    tipo: 'wal',
    caminho: 'slot lab_espiar · test_decoding',
    aprende: 'WAL, LSN e slots de replicação: peek × get e o WAL que um slot parado segura.',
    grupo: 'CDC',
  },
  {
    rota: 'conector',
    titulo: 'Conector Postgres',
    tipo: 'conector',
    caminho: '/connectors/lab-loja',
    aprende: 'A config explicada, pausar, retomar, parar e os offsets do conector (KIP-875).',
    grupo: 'CDC',
  },
  {
    rota: 'eventos',
    titulo: 'Eventos de mudança',
    tipo: 'evento',
    caminho: 'lab.loja.clientes · lab.loja.produtos',
    aprende: 'O envelope before/after/source/op ao vivo, o tombstone e a REPLICA IDENTITY.',
    grupo: 'CDC',
  },
  {
    rota: 'snapshot',
    titulo: 'Snapshot',
    tipo: 'snapshot',
    caminho: 'loja.debezium_signal',
    aprende: 'Snapshot inicial (op=r), modos de snapshot e o snapshot incremental por sinal.',
    grupo: 'CDC',
  },
  {
    rota: 'transformacoes',
    titulo: 'Transformações (SMT)',
    tipo: 'smt',
    caminho: 'lab-transformado.clientes',
    aprende: 'Unwrap, filtro de tombstones, renomear tópicos, mascarar colunas e JSON sem schema.',
    grupo: 'Padrões',
  },
  {
    rota: 'outbox',
    titulo: 'Outbox',
    tipo: 'outbox',
    caminho: 'loja.outbox → lab.outbox.pedido',
    aprende: 'Por que o dual write perde eventos e como o outbox com o EventRouter resolve.',
    grupo: 'Padrões',
  },
  {
    rota: 'schema',
    titulo: 'Mudanças de schema',
    tipo: 'schema',
    caminho: 'ALTER TABLE loja.clientes',
    aprende:
      'Uma coluna nova aparece no próximo evento; o fluxo lógico do Postgres não carrega DDL.',
    grupo: 'Padrões',
  },
  {
    rota: 'server',
    titulo: 'Debezium Server → Valkey Streams',
    tipo: 'server',
    caminho: 'lab-server.loja.produtos',
    aprende: 'O mesmo CDC sem Kafka: o Debezium Server gravando streams no Valkey.',
    grupo: 'Operação',
  },
  {
    rota: 'falhas',
    titulo: 'Falhas e recuperação',
    tipo: 'falha',
    caminho: 'pg_replication_slots',
    aprende: 'Connect parado, WAL retido, retomada sem perda e duplicatas (at-least-once).',
    grupo: 'Operação',
  },
  {
    rota: 'console',
    titulo: 'Console',
    tipo: 'api',
    caminho: 'API do Connect · SQL',
    aprende: 'Chamadas livres à API REST do Kafka Connect e SQL livre no banco loja.',
    grupo: 'Ferramentas',
  },
];
