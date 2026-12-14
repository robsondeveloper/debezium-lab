// Respostas GRAVADAS do backend real (lab no ar, docker compose), só o campo `dados`, tipadas com modelos.ts:
// se um DTO mudar, este arquivo deixa de compilar. Regravar: python3 scripts/gravar-respostas.py (README).
// Listas longas foram cortadas em 12 itens.
import {
  AnaliseTopico,
  Bloqueio,
  BuscaDdl,
  Chamada,
  Cliente,
  ComparacaoServer,
  ComparacaoSmt,
  ConectorResumo,
  Conferencia,
  Credenciais,
  DetalheConector,
  EntradaStream,
  EstadoFalhas,
  EstadoOutbox,
  EstadoSchema,
  EstadoServer,
  EstadoSnapshot,
  EstadoTransformacao,
  EstadoWal,
  EventoCdc,
  IdentidadeReplica,
  LeituraWal,
  Lote,
  OffsetsConector,
  Preparacao,
  Produto,
  Remocao,
  RespostaConnect,
  RespostaSql,
  ResultadoPedido,
  Saude,
  SinalSnapshot,
  Slot,
  Status,
  TopicoCdc,
} from '../core/api/modelos';

export const getSistemaSaude: Saude = {
  estado: 'ATIVO',
  versao: 'Debezium 3.7.1.Final',
  latenciaMs: 10.7,
  detalhe: 'Postgres, Connect (3 conectores RUNNING), Debezium Server UP e Valkey no ar',
};

export const getSistemaStatus: Status = {
  versaoDebezium: '3.7.1.Final',
  versaoConnect: '4.3.1',
  versaoPostgres: '18.7',
  walLevel: 'logical',
  lsnAtual: '0/1D0EEA8',
  componentes: [
    {
      nome: 'Postgres',
      estado: 'ATIVO',
      detalhe: 'loja · wal_level=logical · 4 slots',
    },
    {
      nome: 'Kafka Connect',
      estado: 'ATIVO',
      detalhe: 'worker 4.3.1, 3 conectores',
    },
    {
      nome: 'Debezium Server',
      estado: 'ATIVO',
      detalhe: 'health UP',
    },
    {
      nome: 'Valkey',
      estado: 'ATIVO',
      detalhe: '2 streams do Debezium Server',
    },
  ],
  plugins: [
    {
      classe: 'io.debezium.connector.jdbc.JdbcSinkConnector',
      tipo: 'sink',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.mongodb.MongoDbSinkConnector',
      tipo: 'sink',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.cockroachdb.CockroachDBConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.db2.Db2Connector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.db2as400.As400RpcConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.informix.InformixConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.mariadb.MariaDbConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.mongodb.MongoDbConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.mysql.MySqlConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.oracle.OracleConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.postgresql.PostgresConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
    {
      classe: 'io.debezium.connector.spanner.SpannerConnector',
      tipo: 'source',
      versao: '3.7.1.Final',
    },
  ],
  conectores: [
    {
      nome: 'lab-loja',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_loja',
      topicoPrefixo: 'lab',
    },
    {
      nome: 'lab-outbox',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_outbox',
      topicoPrefixo: 'lab-outbox',
    },
    {
      nome: 'lab-transformado',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_transformado',
      topicoPrefixo: 'lab-transformado',
    },
  ],
  slots: [
    {
      nome: 'lab_loja',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6510,
      restartLsn: '0/1CFB3D8',
      confirmadoLsn: '0/1D078C0',
      walRetidoBytes: 80592,
      walRetido: '79 kB',
      walStatus: 'reserved',
      dono: 'conector lab-loja',
    },
    {
      nome: 'lab_outbox',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6515,
      restartLsn: '0/1C87E10',
      confirmadoLsn: '0/1CFA4C0',
      walRetidoBytes: 553112,
      walRetido: '540 kB',
      walStatus: 'reserved',
      dono: 'conector lab-outbox',
    },
    {
      nome: 'lab_server',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 85,
      restartLsn: '0/1D0A940',
      confirmadoLsn: '0/1D0CF40',
      walRetidoBytes: 17768,
      walRetido: '17 kB',
      walStatus: 'reserved',
      dono: 'Debezium Server',
    },
    {
      nome: 'lab_transformado',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 7003,
      restartLsn: '0/1D07540',
      confirmadoLsn: '0/1D076B8',
      walRetidoBytes: 31080,
      walRetido: '30 kB',
      walStatus: 'reserved',
      dono: 'conector lab-transformado',
    },
  ],
  publications: [
    {
      nome: 'lab_loja',
      tabelas: [
        'loja.clientes',
        'loja.debezium_signal',
        'loja.itens_pedido',
        'loja.pedidos',
        'loja.produtos',
      ],
    },
    {
      nome: 'lab_outbox',
      tabelas: ['loja.outbox'],
    },
    {
      nome: 'lab_server_pub',
      tabelas: ['loja.clientes', 'loja.produtos'],
    },
    {
      nome: 'lab_transformado',
      tabelas: ['loja.clientes'],
    },
  ],
  topicos: [
    {
      nome: 'lab-transformado.clientes',
      mensagens: 29,
      origem: 'conector lab-transformado',
    },
    {
      nome: 'lab.loja.clientes',
      mensagens: 52,
      origem: 'conector lab-loja',
    },
    {
      nome: 'lab.loja.debezium_signal',
      mensagens: 15,
      origem: 'conector lab-loja',
    },
    {
      nome: 'lab.loja.itens_pedido',
      mensagens: 23,
      origem: 'conector lab-loja',
    },
    {
      nome: 'lab.loja.pedidos',
      mensagens: 12,
      origem: 'conector lab-loja',
    },
    {
      nome: 'lab.loja.produtos',
      mensagens: 247,
      origem: 'conector lab-loja',
    },
    {
      nome: 'lab.outbox.pedido',
      mensagens: 7,
      origem: 'conector lab-outbox (EventRouter) e o dual write',
    },
  ],
};

export const postSistemaPreparar: Preparacao = {
  passos: [
    {
      descricao: 'wal_level = logical (decodificação lógica habilitada)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao:
        'Publication lab_loja (loja.clientes, loja.produtos, loja.pedidos, loja.itens_pedido, loja.debezium_signal)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'Publication lab_outbox (loja.outbox)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'Publication lab_transformado (loja.clientes)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'REPLICA IDENTITY FULL em loja.clientes',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'REPLICA IDENTITY DEFAULT em loja.produtos',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'Conector lab-loja (slot lab_loja, tópicos lab.loja.*)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao: 'Conector lab-outbox (slot lab_outbox, EventRouter → lab.outbox.pedido)',
      situacao: 'JA_EXISTIA',
    },
    {
      descricao:
        'Conector lab-transformado (slot lab_transformado, SMTs → lab-transformado.clientes)',
      situacao: 'JA_EXISTIA',
    },
  ],
};

export const getSistemaCredenciais: Credenciais = {
  enderecos: [
    {
      nome: 'Frontend do lab',
      url: 'http://localhost:25200',
    },
    {
      nome: 'API do backend (Swagger)',
      url: 'http://localhost:29080/q/swagger-ui',
    },
    {
      nome: 'API REST do Kafka Connect',
      url: 'http://localhost:28083',
    },
    {
      nome: 'Postgres (banco loja)',
      url: 'postgresql://localhost:25436/loja',
    },
    {
      nome: 'Kafka (listener externo)',
      url: 'localhost:29095',
    },
    {
      nome: 'Valkey',
      url: 'redis://localhost:36379',
    },
  ],
  usuarios: [
    {
      usuario: 'lab_admin',
      senha: 'lab_admin_senha',
      papel: 'superusuário do banco loja (backend, console, publications)',
    },
    {
      usuario: 'lab_cdc',
      senha: 'lab_cdc_senha',
      papel: 'REPLICATION + SELECT nas tabelas (conectores e Debezium Server)',
    },
  ],
  comandos: [
    'docker exec -it debezium-lab-postgres psql -U lab_admin -d loja',
    "curl -s 'http://localhost:28083/connectors?expand=status' | jq",
    'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --property print.key=true',
    'docker exec -it debezium-lab-valkey valkey-cli XREVRANGE lab-server.loja.produtos + - COUNT 3',
    'docker exec debezium-lab-debezium-server curl -s localhost:8080/q/health',
  ],
  observacao:
    'Senhas fixas de estudo, só para este lab: os serviços escutam apenas em 127.0.0.1. Em produção, use senhas fortes, TLS e um ConfigProvider no Connect (a API REST devolve a config dos conectores, inclusive database.password).',
};

export const postWalEspiao: Slot = {
  nome: 'lab_espiar',
  plugin: 'test_decoding',
  ativo: false,
  pidAtivo: null,
  restartLsn: '0/1D0EEA8',
  confirmadoLsn: '0/1D0EEE0',
  walRetidoBytes: 56,
  walRetido: '56 B',
  walStatus: 'reserved',
  dono: 'módulo 2 (espião)',
};

export const putProduto: Produto = {
  id: 7,
  sku: 'SKU-CANECA-2',
  nome: 'Caneca térmica',
  preco: '41.90',
  estoque: 33,
};

export const getWal: EstadoWal = {
  walLevel: 'logical',
  lsnAtual: '0/1D0EF80',
  lsnAtualNumero: 30470016,
  segmentoAtual: '000000010000000000000001',
  slots: [
    {
      nome: 'lab_espiar',
      plugin: 'test_decoding',
      ativo: false,
      pidAtivo: null,
      restartLsn: '0/1D0EEA8',
      confirmadoLsn: '0/1D0EEE0',
      walRetidoBytes: 216,
      walRetido: '216 B',
      walStatus: 'reserved',
      dono: 'módulo 2 (espião)',
    },
    {
      nome: 'lab_loja',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6510,
      restartLsn: '0/1CFB3D8',
      confirmadoLsn: '0/1D078C0',
      walRetidoBytes: 80808,
      walRetido: '79 kB',
      walStatus: 'reserved',
      dono: 'conector lab-loja',
    },
    {
      nome: 'lab_outbox',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6515,
      restartLsn: '0/1C87E10',
      confirmadoLsn: '0/1CFA4C0',
      walRetidoBytes: 553328,
      walRetido: '540 kB',
      walStatus: 'reserved',
      dono: 'conector lab-outbox',
    },
    {
      nome: 'lab_server',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 85,
      restartLsn: '0/1D0A940',
      confirmadoLsn: '0/1D0CF40',
      walRetidoBytes: 17984,
      walRetido: '18 kB',
      walStatus: 'reserved',
      dono: 'Debezium Server',
    },
    {
      nome: 'lab_transformado',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 7003,
      restartLsn: '0/1D07540',
      confirmadoLsn: '0/1D076B8',
      walRetidoBytes: 31296,
      walRetido: '31 kB',
      walStatus: 'reserved',
      dono: 'conector lab-transformado',
    },
  ],
  espiaoExiste: true,
};

export const postWalEspiar: LeituraWal = {
  modo: 'PEEK',
  mudancas: [
    {
      lsn: '0/1D0EEE0',
      xid: 937,
      dados: 'BEGIN 937',
    },
    {
      lsn: '0/1D0EEE0',
      xid: 937,
      dados:
        "table loja.produtos: UPDATE: id[integer]:7 sku[text]:'SKU-CANECA-2' nome[text]:'Caneca térmica' preco[numeric]:41.90 estoque[integer]:33",
    },
    {
      lsn: '0/1D0EF80',
      xid: 937,
      dados: 'COMMIT 937',
    },
  ],
  confirmadoAntes: '0/1D0EEE0',
  confirmadoDepois: '0/1D0EEE0',
};

export const postWalConsumir: LeituraWal = {
  modo: 'GET',
  mudancas: [
    {
      lsn: '0/1D0EEE0',
      xid: 937,
      dados: 'BEGIN 937',
    },
    {
      lsn: '0/1D0EEE0',
      xid: 937,
      dados:
        "table loja.produtos: UPDATE: id[integer]:7 sku[text]:'SKU-CANECA-2' nome[text]:'Caneca térmica' preco[numeric]:41.90 estoque[integer]:33",
    },
    {
      lsn: '0/1D0EF80',
      xid: 937,
      dados: 'COMMIT 937',
    },
  ],
  confirmadoAntes: '0/1D0EEE0',
  confirmadoDepois: '0/1D0EF80',
};

export const deleteWalEspiao: Remocao = {
  nome: 'lab_espiar',
  removido: true,
};

export const getConectores: ConectorResumo[] = [
  {
    nome: 'lab-loja',
    estado: 'RUNNING',
    tarefas: [
      {
        id: 0,
        estado: 'RUNNING',
        trace: null,
      },
    ],
    tipo: 'source',
    slot: 'lab_loja',
    topicoPrefixo: 'lab',
  },
  {
    nome: 'lab-outbox',
    estado: 'RUNNING',
    tarefas: [
      {
        id: 0,
        estado: 'RUNNING',
        trace: null,
      },
    ],
    tipo: 'source',
    slot: 'lab_outbox',
    topicoPrefixo: 'lab-outbox',
  },
  {
    nome: 'lab-transformado',
    estado: 'RUNNING',
    tarefas: [
      {
        id: 0,
        estado: 'RUNNING',
        trace: null,
      },
    ],
    tipo: 'source',
    slot: 'lab_transformado',
    topicoPrefixo: 'lab-transformado',
  },
];

export const getConectorLoja: DetalheConector = {
  resumo: {
    nome: 'lab-loja',
    estado: 'RUNNING',
    tarefas: [
      {
        id: 0,
        estado: 'RUNNING',
        trace: null,
      },
    ],
    tipo: 'source',
    slot: 'lab_loja',
    topicoPrefixo: 'lab',
  },
  config: [
    {
      chave: 'connector.class',
      valor: 'io.debezium.connector.postgresql.PostgresConnector',
      explicacao:
        'Classe do conector: o Debezium para PostgreSQL (há um por banco: MySQL, Oracle, SQL Server...)',
    },
    {
      chave: 'tasks.max',
      valor: '1',
      explicacao: 'O conector Postgres usa sempre 1 tarefa: um slot só pode ter um leitor',
    },
    {
      chave: 'database.hostname',
      valor: 'postgres',
      explicacao: 'Endereço do Postgres visto pelo Connect (rede do compose)',
    },
    {
      chave: 'database.port',
      valor: '5432',
      explicacao: 'Porta do Postgres dentro da rede do compose',
    },
    {
      chave: 'database.user',
      valor: 'lab_cdc',
      explicacao:
        'lab_cdc: só REPLICATION + SELECT nas tabelas do lab (não é dono nem superusuário)',
    },
    {
      chave: 'database.password',
      valor: 'lab_••••',
      explicacao:
        'A API do Connect devolve a senha EM CLARO: aqui ela aparece mascarada. Em produção, use um ConfigProvider (${file:...}, ${vault:...} com o OpenBao) e proteja a API do Connect',
    },
    {
      chave: 'database.dbname',
      valor: 'loja',
      explicacao: 'Banco de onde vêm as mudanças (um slot lógico pertence a um banco)',
    },
    {
      chave: 'topic.prefix',
      valor: 'lab',
      explicacao:
        'Prefixo dos tópicos e nome lógico do servidor: loja.clientes vira <prefixo>.loja.clientes',
    },
    {
      chave: 'plugin.name',
      valor: 'pgoutput',
      explicacao:
        'Plugin de decodificação lógica: pgoutput, embutido no Postgres 10+ (o test_decoding do módulo 2 é só didático)',
    },
    {
      chave: 'slot.name',
      valor: 'lab_loja',
      explicacao: 'Slot de replicação PRÓPRIO deste conector: guarda o LSN confirmado no Postgres',
    },
    {
      chave: 'slot.drop.on.stop',
      valor: 'false',
      explicacao: 'false: parar o conector não apaga o slot (a posição é preservada)',
    },
    {
      chave: 'publication.name',
      valor: 'lab_loja',
      explicacao: 'Publication que diz quais tabelas o pgoutput envia',
    },
  ],
  topicos: [
    '__debezium-heartbeat.lab',
    'lab.loja.clientes',
    'lab.loja.debezium_signal',
    'lab.loja.itens_pedido',
    'lab.loja.pedidos',
    'lab.loja.produtos',
  ],
};

export const getConectorLojaOffsets: OffsetsConector = {
  offsets: [
    {
      particao: {
        server: 'lab',
      },
      offset: {
        lsn_proc: 30440096,
        lsn_events_processed: 1,
        messageType: 'INSERT',
        lsn_commit: 30439616,
        lsn: 30440096,
        txId: 911,
        ts_usec: 1797275887376728,
      },
    },
  ],
  lsn: '0/1D07AA0',
  lsnNumero: 30440096,
  slot: 'lab_loja',
  slotConfirmado: '0/1D078C0',
};

export const postCliente: Cliente = {
  id: 42,
  nome: 'Cliente gravado',
  email: 'gravado-204194@exemplo.com.br',
  cidade: 'Cuiabá',
  criadoEm: '2026-12-14T15:19:08.753987-04:00',
};

export const getClientes: Cliente[] = [
  {
    id: 42,
    nome: 'Cliente gravado',
    email: 'gravado-204194@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:19:08.753987-04:00',
  },
  {
    id: 41,
    nome: 'Cliente gravado',
    email: 'gravado-20417a@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:18:42.156102-04:00',
  },
  {
    id: 40,
    nome: 'Teste SSE',
    email: 'sse-30687@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:18:07.376191-04:00',
  },
  {
    id: 39,
    nome: 'Cliente WAL',
    email: 'teste-1bd7ef38@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:01:24.729186-04:00',
  },
  {
    id: 38,
    nome: 'Cliente schema 58c067',
    email: 'schema-58c067@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:01:14.571409-04:00',
  },
  {
    id: 37,
    nome: 'Cliente lote 45ad1241',
    email: 'lote-45ad1241@exemplo.com.br',
    cidade: 'Tangará da Serra',
    criadoEm: '2026-12-14T15:01:08.903745-04:00',
  },
  {
    id: 36,
    nome: 'Cliente lote 84d8a0af',
    email: 'lote-84d8a0af@exemplo.com.br',
    cidade: 'Sinop',
    criadoEm: '2026-12-14T15:01:08.901747-04:00',
  },
  {
    id: 35,
    nome: 'Cliente lote c07057bf',
    email: 'lote-c07057bf@exemplo.com.br',
    cidade: 'Rondonópolis',
    criadoEm: '2026-12-14T15:01:08.899620-04:00',
  },
  {
    id: 34,
    nome: 'Cliente lote fac17094',
    email: 'lote-fac17094@exemplo.com.br',
    cidade: 'Várzea Grande',
    criadoEm: '2026-12-14T15:01:08.897209-04:00',
  },
  {
    id: 33,
    nome: 'Cliente lote fb249838',
    email: 'lote-fb249838@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:01:08.893753-04:00',
  },
  {
    id: 30,
    nome: 'Cliente WAL',
    email: 'teste-9693998d@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:00:34.238427-04:00',
  },
  {
    id: 29,
    nome: 'Cliente schema 03a710',
    email: 'schema-03a710@exemplo.com.br',
    cidade: 'Cuiabá',
    criadoEm: '2026-12-14T15:00:24.719262-04:00',
  },
];

export const getProdutos: Produto[] = [
  {
    id: 1,
    sku: 'SKU-CAFE-1',
    nome: 'Café especial P',
    preco: '35.91',
    estoque: 31,
  },
  {
    id: 2,
    sku: 'SKU-CAFE-2',
    nome: 'Café especial M',
    preco: '39.90',
    estoque: 45,
  },
  {
    id: 3,
    sku: 'SKU-CAFE-3',
    nome: 'Café especial G',
    preco: '45.89',
    estoque: 58,
  },
  {
    id: 4,
    sku: 'SKU-CAFE-4',
    nome: 'Café especial Preto',
    preco: '41.90',
    estoque: 69,
  },
  {
    id: 5,
    sku: 'SKU-CAFE-5',
    nome: 'Café especial Edição limitada',
    preco: '55.86',
    estoque: 83,
  },
  {
    id: 6,
    sku: 'SKU-CANECA-1',
    nome: 'Caneca de cerâmica P',
    preco: '44.91',
    estoque: 39,
  },
  {
    id: 7,
    sku: 'SKU-CANECA-2',
    nome: 'Caneca térmica',
    preco: '41.90',
    estoque: 33,
  },
  {
    id: 8,
    sku: 'SKU-CANECA-3',
    nome: 'Caneca de cerâmica G',
    preco: '57.39',
    estoque: 63,
  },
  {
    id: 9,
    sku: 'SKU-CANECA-4',
    nome: 'Caneca de cerâmica Preto',
    preco: '52.40',
    estoque: 78,
  },
  {
    id: 10,
    sku: 'SKU-CANECA-5',
    nome: 'Caneca de cerâmica Edição limitada',
    preco: '69.86',
    estoque: 90,
  },
  {
    id: 11,
    sku: 'SKU-MOCHILA-1',
    nome: 'Mochila urbana P',
    preco: '206.10',
    estoque: 45,
  },
  {
    id: 12,
    sku: 'SKU-MOCHILA-2',
    nome: 'Mochila urbana M',
    preco: '229.00',
    estoque: 58,
  },
];

export const getIdentidade: IdentidadeReplica[] = [
  {
    tabela: 'clientes',
    modo: 'FULL',
  },
  {
    tabela: 'produtos',
    modo: 'DEFAULT',
  },
  {
    tabela: 'pedidos',
    modo: 'DEFAULT',
  },
  {
    tabela: 'itens_pedido',
    modo: 'DEFAULT',
  },
];

export const getRecentesClientes: EventoCdc[] = [
  {
    id: 'lab.loja.clientes-0-48',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 48,
    timestamp: '2026-12-14T19:01:25.476Z',
    formato: 'ENVELOPE',
    chave: {
      id: 39,
    },
    op: 'c',
    before: null,
    after: {
      id: 39,
      nome: 'Cliente WAL',
      email: 'teste-1bd7ef38@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T19:01:24.729186Z',
    },
    source: {
      conector: 'lab',
      lsn: 30438776,
      lsnTexto: '0/1D07578',
      txId: 907,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797274884729,
    },
    tsMs: 1797274885133,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3178,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 48', 'chave: {id=39}', 'op: c', 'lsn: 0/1D07578 · txId 907'],
      corpo: null,
      resposta: 'op=c (3178 bytes)',
      erro: null,
    },
  },
  {
    id: 'lab.loja.clientes-0-49',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 49,
    timestamp: '2026-12-14T19:18:07.498Z',
    formato: 'ENVELOPE',
    chave: {
      id: 40,
    },
    op: 'c',
    before: null,
    after: {
      id: 40,
      nome: 'Teste SSE',
      email: 'sse-30687@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T19:18:07.376191Z',
    },
    source: {
      conector: 'lab',
      lsn: 30440096,
      lsnTexto: '0/1D07AA0',
      txId: 911,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275887376,
    },
    tsMs: 1797275887464,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3171,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 49', 'chave: {id=40}', 'op: c', 'lsn: 0/1D07AA0 · txId 911'],
      corpo: null,
      resposta: 'op=c (3171 bytes)',
      erro: null,
    },
  },
  {
    id: 'lab.loja.clientes-0-50',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 50,
    timestamp: '2026-12-14T19:18:42.595Z',
    formato: 'ENVELOPE',
    chave: {
      id: 41,
    },
    op: 'c',
    before: null,
    after: {
      id: 41,
      nome: 'Cliente gravado',
      email: 'gravado-20417a@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T19:18:42.156102Z',
    },
    source: {
      conector: 'lab',
      lsn: 30452088,
      lsnTexto: '0/1D0A978',
      txId: 913,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275922158,
    },
    tsMs: 1797275922492,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3182,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 50', 'chave: {id=41}', 'op: c', 'lsn: 0/1D0A978 · txId 913'],
      corpo: null,
      resposta: 'op=c (3182 bytes)',
      erro: null,
    },
  },
  {
    id: 'lab.loja.clientes-0-51',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 51,
    timestamp: '2026-12-14T19:18:52.142Z',
    formato: 'ENVELOPE',
    chave: {
      id: 3,
    },
    op: 'u',
    before: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Várzea Grande',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    after: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Primavera do Leste',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    source: {
      conector: 'lab',
      lsn: 30461496,
      lsnTexto: '0/1D0CE38',
      txId: 934,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275931183,
    },
    tsMs: 1797275931654,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3319,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 51', 'chave: {id=3}', 'op: u', 'lsn: 0/1D0CE38 · txId 934'],
      corpo: null,
      resposta: 'op=u (3319 bytes)',
      erro: null,
    },
  },
  {
    id: 'lab.loja.clientes-0-52',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 52,
    timestamp: '2026-12-14T19:19:09.230Z',
    formato: 'ENVELOPE',
    chave: {
      id: 42,
    },
    op: 'c',
    before: null,
    after: {
      id: 42,
      nome: 'Cliente gravado',
      email: 'gravado-204194@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T19:19:08.753987Z',
    },
    source: {
      conector: 'lab',
      lsn: 30470016,
      lsnTexto: '0/1D0EF80',
      txId: 938,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275948755,
    },
    tsMs: 1797275948960,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3182,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 52', 'chave: {id=42}', 'op: c', 'lsn: 0/1D0EF80 · txId 938'],
      corpo: null,
      resposta: 'op=c (3182 bytes)',
      erro: null,
    },
  },
];

export const getTopicosCdc: TopicoCdc[] = [
  {
    nome: 'lab-transformado.clientes',
    mensagens: 30,
    origem: 'conector lab-transformado',
  },
  {
    nome: 'lab.loja.clientes',
    mensagens: 53,
    origem: 'conector lab-loja',
  },
  {
    nome: 'lab.loja.debezium_signal',
    mensagens: 15,
    origem: 'conector lab-loja',
  },
  {
    nome: 'lab.loja.itens_pedido',
    mensagens: 23,
    origem: 'conector lab-loja',
  },
  {
    nome: 'lab.loja.pedidos',
    mensagens: 12,
    origem: 'conector lab-loja',
  },
  {
    nome: 'lab.loja.produtos',
    mensagens: 248,
    origem: 'conector lab-loja',
  },
  {
    nome: 'lab.outbox.pedido',
    mensagens: 7,
    origem: 'conector lab-outbox (EventRouter) e o dual write',
  },
];

export const postLote: Lote = {
  operacao: 'ALTERAR_PRODUTOS',
  quantidade: 5,
  tabela: 'loja.produtos',
  topico: 'lab.loja.produtos',
  ids: [27, 32, 35, 47, 43],
  lsnInicial: '0/1D0F0C8',
  lsnInicialNumero: 30470344,
  lsnFinal: '0/1D0F418',
  lsnFinalNumero: 30471192,
};

export const getSnapshot: EstadoSnapshot = {
  modoConfigurado: 'initial',
  modos: [
    {
      modo: 'initial',
      descricao: 'Foto das tabelas na primeira subida (op=r), depois streaming. O padrão',
    },
    {
      modo: 'always',
      descricao: 'Foto das tabelas a cada início do conector, depois streaming',
    },
    {
      modo: 'initial_only',
      descricao: 'Só a foto inicial; o conector para depois dela',
    },
    {
      modo: 'no_data',
      descricao: 'Sem foto: só as mudanças a partir de agora (antes chamado never)',
    },
    {
      modo: 'when_needed',
      descricao: 'Foto só quando não há offset ou quando o slot perdeu a posição',
    },
    {
      modo: 'configuration_based',
      descricao: 'Decide pelas propriedades snapshot.mode.configuration.based.*',
    },
    {
      modo: 'custom',
      descricao: 'Implementação própria da interface Snapshotter',
    },
  ],
  sinais: [
    {
      id: 'sinal-8ce6a2',
      tipo: 'execute-snapshot',
      dados: '{"data-collections":["loja.produtos"],"type":"incremental"}',
    },
    {
      id: '1d7d7756-fe79-472f-a459-8c57083c5078-open',
      tipo: 'snapshot-window-open',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:00:29.182562965Z", "correlationId": "sinal-8ce6a2", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: '1d7d7756-fe79-472f-a459-8c57083c5078-close',
      tipo: 'snapshot-window-close',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:00:29.182562965Z", "closeWindowTimestamp": "2026-12-14T19:00:29.189508715Z", "correlationId": "sinal-8ce6a2", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: '9f2cbb57-b710-489f-877e-fad983d1e432-open',
      tipo: 'snapshot-window-open',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:00:29.197824257Z", "correlationId": "sinal-8ce6a2", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: '9f2cbb57-b710-489f-877e-fad983d1e432-close',
      tipo: 'snapshot-window-close',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:00:29.197824257Z", "closeWindowTimestamp": "2026-12-14T19:00:29.199091340Z", "correlationId": "sinal-8ce6a2", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: 'sinal-a42225',
      tipo: 'execute-snapshot',
      dados: '{"data-collections":["loja.produtos"],"type":"incremental"}',
    },
    {
      id: '13bd039f-a87c-4c47-9cad-50efca44c8ec-open',
      tipo: 'snapshot-window-open',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:01:20.034654627Z", "correlationId": "sinal-a42225", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: '13bd039f-a87c-4c47-9cad-50efca44c8ec-close',
      tipo: 'snapshot-window-close',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:01:20.034654627Z", "closeWindowTimestamp": "2026-12-14T19:01:20.044202211Z", "correlationId": "sinal-a42225", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: 'fdb8044b-e2e6-4385-8948-dc109e506842-open',
      tipo: 'snapshot-window-open',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:01:20.050569794Z", "correlationId": "sinal-a42225", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: 'fdb8044b-e2e6-4385-8948-dc109e506842-close',
      tipo: 'snapshot-window-close',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:01:20.050569794Z", "closeWindowTimestamp": "2026-12-14T19:01:20.051656669Z", "correlationId": "sinal-a42225", "dataCollectionId": "loja.produtos"}',
    },
    {
      id: 'sinal-15683d',
      tipo: 'execute-snapshot',
      dados: '{"data-collections":["loja.produtos"],"type":"incremental"}',
    },
    {
      id: '583a4d98-7fb4-42c8-8485-661724dc6a2e-open',
      tipo: 'snapshot-window-open',
      dados:
        '{"openWindowTimestamp": "2026-12-14T19:18:44.014138042Z", "correlationId": "sinal-15683d", "dataCollectionId": "loja.produtos"}',
    },
  ],
  tabelas: [
    {
      tabela: 'loja.produtos',
      linhas: 50,
    },
    {
      tabela: 'loja.clientes',
      linhas: 38,
    },
  ],
};

export const postSnapshotIncremental: SinalSnapshot = {
  sinalId: 'sinal-c4f0f8',
  tabela: 'loja.produtos',
  alteracoes: 10,
  lsnInicial: '0/1D0F418',
};

export const getSnapshotAnalise: AnaliseTopico = {
  topico: 'lab.loja.produtos',
  tabela: 'loja.produtos',
  eventosLidos: 313,
  porOp: {
    r: 250,
    u: 63,
  },
  incrementais: 200,
  chaves: 50,
  linhasNoBanco: 50,
  divergencias: [],
  consistente: true,
};

export const getTransformacoes: EstadoTransformacao = {
  conector: {
    nome: 'lab-transformado',
    estado: 'RUNNING',
    tarefas: [
      {
        id: 0,
        estado: 'RUNNING',
        trace: null,
      },
    ],
    tipo: 'source',
    slot: 'lab_transformado',
    topicoPrefixo: 'lab-transformado',
  },
  mascararEmail: false,
  schemasJson: true,
  smts: [
    {
      nome: 'unwrap',
      tipo: 'io.debezium.transforms.ExtractNewRecordState',
      descricao:
        'Achata o envelope: o valor vira só o after, com __op e __source_ts_ms (add.fields=op,source.ts_ms)',
    },
    {
      nome: 'semTombstone',
      tipo: 'org.apache.kafka.connect.transforms.Filter',
      descricao:
        'Descarta os tombstones (predicate RecordIsTombstone): o tópico não terá registros de valor nulo',
    },
    {
      nome: 'rota',
      tipo: 'org.apache.kafka.connect.transforms.RegexRouter',
      descricao: 'Renomeia o tópico: lab-transformado.loja.(.*) → lab-transformado.$1',
    },
  ],
  topicoOriginal: 'lab.loja.clientes',
  topicoTransformado: 'lab-transformado.clientes',
};

export const postTransformacoesComparar: ComparacaoSmt = {
  clienteId: 3,
  original: {
    id: 'lab.loja.clientes-0-53',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 53,
    timestamp: '2026-12-14T19:19:18.271Z',
    formato: 'ENVELOPE',
    chave: {
      id: 3,
    },
    op: 'u',
    before: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Primavera do Leste',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    after: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    source: {
      conector: 'lab',
      lsn: 30475160,
      lsnTexto: '0/1D10398',
      txId: 959,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275957758,
    },
    tsMs: 1797275958132,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3312,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 53', 'chave: {id=3}', 'op: u', 'lsn: 0/1D10398 · txId 959'],
      corpo: null,
      resposta: 'op=u (3312 bytes)',
      erro: null,
    },
  },
  transformado: {
    id: 'lab-transformado.clientes-0-30',
    topico: 'lab-transformado.clientes',
    particao: 0,
    offset: 30,
    timestamp: '2026-12-14T19:19:18.264Z',
    formato: 'PLANO',
    chave: {
      id: 3,
    },
    op: 'u',
    before: null,
    after: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T17:11:42.022663Z',
      __deleted: 'false',
      __op: 'u',
      __source_ts_ms: 1797275957758,
    },
    source: null,
    tsMs: 1797275957758,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab-transformado',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275ee-5a33-754c-a7c9-95c1cdf8d037',
    },
    bytes: 825,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"},{"type":"string","optional":true,"field":"__deleted"},{"type":"string","optional":true,"field":"__op"},{"type":"int64","optional":true,"field":"__source_ts_ms"}],"optional":false,"name":"lab-transformado.loja.clientes.Value"},"payload":{"id":3,"nome":"Carla Mendes","email":"carla.mendes@exemplo.com.br","cidade":"Cuiabá","criado_em":"2026-12-14T17:11:42.022663Z","__deleted":"false","__op":"u","__source_ts_ms":1797275957758}}',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab-transformado.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab-transformado.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 30', 'chave: {id=3}', 'op: u'],
      corpo: null,
      resposta: 'op=u (825 bytes)',
      erro: null,
    },
  },
  bytesOriginal: 3312,
  bytesTransformado: 825,
};

export const postOutboxPedido: ResultadoPedido = {
  modo: 'OUTBOX',
  pedidoId: 15,
  pedidoNoBanco: true,
  destinoEvento: 'VIA_CDC',
  explicacao:
    'A linha da outbox foi commitada na mesma transação do pedido e já está no WAL: o conector lab-outbox publica o evento, mesmo que o processo caia logo depois do COMMIT.',
};

export const getOutbox: EstadoOutbox = {
  topico: 'lab.outbox.pedido',
  linhasOutbox: 7,
  eventosNoTopico: 7,
  pedidos: [
    {
      id: 15,
      clienteId: 3,
      total: '240.45',
      criadoEm: '2026-12-14T15:19:18.502821-04:00',
      eventos: 0,
    },
    {
      id: 14,
      clienteId: 33,
      total: '487.59',
      criadoEm: '2026-12-14T15:18:52.380477-04:00',
      eventos: 1,
    },
    {
      id: 13,
      clienteId: 7,
      total: '458.27',
      criadoEm: '2026-12-14T15:01:12.366261-04:00',
      eventos: 1,
    },
    {
      id: 11,
      clienteId: 29,
      total: '1538.56',
      criadoEm: '2026-12-14T15:01:11.240624-04:00',
      eventos: 1,
    },
    {
      id: 10,
      clienteId: 25,
      total: '614.70',
      criadoEm: '2026-12-14T15:01:10.075836-04:00',
      eventos: 1,
    },
    {
      id: 9,
      clienteId: 35,
      total: '39.90',
      criadoEm: '2026-12-14T15:01:10.058547-04:00',
      eventos: 0,
    },
    {
      id: 8,
      clienteId: 27,
      total: '793.80',
      criadoEm: '2026-12-14T15:00:23.099392-04:00',
      eventos: 1,
    },
    {
      id: 6,
      clienteId: 27,
      total: '458.40',
      criadoEm: '2026-12-14T15:00:21.998983-04:00',
      eventos: 1,
    },
    {
      id: 5,
      clienteId: 9,
      total: '1575.28',
      criadoEm: '2026-12-14T15:00:20.827304-04:00',
      eventos: 1,
    },
    {
      id: 4,
      clienteId: 10,
      total: '230.66',
      criadoEm: '2026-12-14T15:00:20.810100-04:00',
      eventos: 0,
    },
    {
      id: 3,
      clienteId: 4,
      total: '4460.20',
      criadoEm: '2026-12-14T14:55:49.581906-04:00',
      eventos: 0,
    },
    {
      id: 2,
      clienteId: 15,
      total: '167.90',
      criadoEm: '2026-12-14T14:55:49.567063-04:00',
      eventos: 0,
    },
  ],
  pedidosSemEvento: [1, 2, 3, 4, 9, 15],
};

export const getSchema: EstadoSchema = {
  colunas: [
    {
      nome: 'id',
      tipo: 'integer',
      nulo: false,
    },
    {
      nome: 'nome',
      tipo: 'text',
      nulo: false,
    },
    {
      nome: 'email',
      tipo: 'text',
      nulo: false,
    },
    {
      nome: 'cidade',
      tipo: 'text',
      nulo: false,
    },
    {
      nome: 'criado_em',
      tipo: 'timestamp with time zone',
      nulo: false,
    },
  ],
  temTelefone: false,
  ultimoEvento: {
    id: 'lab.loja.clientes-0-53',
    topico: 'lab.loja.clientes',
    particao: 0,
    offset: 53,
    timestamp: '2026-12-14T19:19:18.271Z',
    formato: 'ENVELOPE',
    chave: {
      id: 3,
    },
    op: 'u',
    before: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Primavera do Leste',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    after: {
      id: 3,
      nome: 'Carla Mendes',
      email: 'carla.mendes@exemplo.com.br',
      cidade: 'Cuiabá',
      criado_em: '2026-12-14T17:11:42.022663Z',
    },
    source: {
      conector: 'lab',
      lsn: 30475160,
      lsnTexto: '0/1D10398',
      txId: 959,
      schema: 'loja',
      tabela: 'clientes',
      snapshot: 'false',
      tsMs: 1797275957758,
    },
    tsMs: 1797275958132,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 3312,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"email"},{"type":"string","optional":false,"field":"cidade"},{"type":"string","optional":false,"name":"io.debezium.time.ZonedTimestamp","version":1,"default":"1970-01-01T00:00:00.000000Z","field":"criado_em"}],"optional":true,"name":"lab.loja.clientes.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"seque…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.clientes-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 53', 'chave: {id=3}', 'op: u', 'lsn: 0/1D10398 · txId 959'],
      corpo: null,
      resposta: 'op=u (3312 bytes)',
      erro: null,
    },
  },
  camposNoUltimoEvento: ['id', 'nome', 'email', 'cidade', 'criado_em'],
};

export const getSchemaDdl: BuscaDdl = {
  topicos: [
    'lab.loja.clientes',
    'lab.loja.debezium_signal',
    'lab.loja.itens_pedido',
    'lab.loja.pedidos',
    'lab.loja.produtos',
  ],
  eventosLidos: 424,
  eventosDdl: 0,
  explicacao:
    'O fluxo lógico do Postgres (pgoutput) não carrega DDL: um ALTER TABLE não vira evento. O Debezium só descobre a coluna nova quando chega a próxima mudança na tabela (a mensagem Relation do pgoutput traz as colunas atuais). Diferente do MySQL, não existe tópico de histórico de schema; para versionar contratos, use um registro de schemas (Avro/JSON Schema) e evolua de forma compatível.',
};

export const getServer: EstadoServer = {
  saude: {
    estado: 'UP',
    checks: [
      {
        nome: 'debezium',
        estado: 'UP',
      },
      {
        nome: 'debezium',
        estado: 'UP',
      },
      {
        nome: 'MongoDB connection health check',
        estado: 'UP',
      },
      {
        nome: 'Database connections health check',
        estado: 'UP',
      },
    ],
  },
  streams: [
    {
      chave: 'lab-server.loja.clientes',
      tamanho: 54,
      primeiroId: '1797268311778-0',
      ultimoId: '1797275958282-0',
      grupos: 0,
    },
    {
      chave: 'lab-server.loja.produtos',
      tamanho: 129,
      primeiroId: '1797268311779-0',
      ultimoId: '1797275951256-2',
      grupos: 0,
    },
  ],
  offsets: [
    {
      campo: '["redis",{"server":"lab-server"}]',
      valor:
        '{"lsn_proc":30475160,"lsn_events_processed":1,"messageType":"UPDATE","lsn_commit":30473392,"lsn":30475160,"txId":959,"ts_usec":1797275957758056}',
    },
  ],
};

export const getServerStream: EntradaStream[] = [
  {
    id: '1797275951256-2',
    instante: '2026-12-14T15:19:11.256-04:00',
    chave: '{"id":15}',
    valor:
      '{"before":null,"after":{"id":15,"sku":"SKU-MOCHILA-5","nome":"Mochila urbana Edição limitada","preco":"320.60","estoque":98},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275950552,"snapshot":"false","db":"loja","sequence":"[\\"30473208\\",\\"30473208\\"]","ts_us":1797275950552216,"ts_ns":1797275950552216000,"schema":"loja","table":"produtos","txId":954,"lsn":30473208,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275951014,"ts_us":1797275951014470,"ts_ns":1797275951014470096}',
    op: 'u',
    bytes: 562,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
  {
    id: '1797275951256-1',
    instante: '2026-12-14T15:19:11.256-04:00',
    chave: '{"id":30}',
    valor:
      '{"before":null,"after":{"id":30,"sku":"SKU-FONE-5","nome":"Fone de ouvido Edição limitada","preco":"488.60","estoque":32},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275950551,"snapshot":"false","db":"loja","sequence":"[\\"30473032\\",\\"30473032\\"]","ts_us":1797275950551569,"ts_ns":1797275950551569000,"schema":"loja","table":"produtos","txId":953,"lsn":30473032,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275951014,"ts_us":1797275951014133,"ts_ns":1797275951014133179}',
    op: 'u',
    bytes: 559,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
  {
    id: '1797275951256-0',
    instante: '2026-12-14T15:19:11.256-04:00',
    chave: '{"id":11}',
    valor:
      '{"before":null,"after":{"id":11,"sku":"SKU-MOCHILA-1","nome":"Mochila urbana P","preco":"206.10","estoque":46},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275950550,"snapshot":"false","db":"loja","sequence":"[\\"30472640\\",\\"30472864\\"]","ts_us":1797275950550949,"ts_ns":1797275950550949000,"schema":"loja","table":"produtos","txId":952,"lsn":30472864,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275951013,"ts_us":1797275951013814,"ts_ns":1797275951013814679}',
    op: 'u',
    bytes: 546,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
  {
    id: '1797275951255-6',
    instante: '2026-12-14T15:19:11.255-04:00',
    chave: '{"id":43}',
    valor:
      '{"before":null,"after":{"id":43,"sku":"SKU-LUMINARIA-3","nome":"Luminária de mesa G","preco":"228.85","estoque":26},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275950550,"snapshot":"false","db":"loja","sequence":"[\\"30472472\\",\\"30472472\\"]","ts_us":1797275950550251,"ts_ns":1797275950550251000,"schema":"loja","table":"produtos","txId":951,"lsn":30472472,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275951013,"ts_us":1797275951013496,"ts_ns":1797275951013496721}',
    op: 'u',
    bytes: 552,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
  {
    id: '1797275951255-5',
    instante: '2026-12-14T15:19:11.255-04:00',
    chave: '{"id":49}',
    valor:
      '{"before":null,"after":{"id":49,"sku":"SKU-CADEIRA-4","nome":"Cadeira ergonômica Preto","preco":"1354.50","estoque":43},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275950549,"snapshot":"false","db":"loja","sequence":"[\\"30472296\\",\\"30472296\\"]","ts_us":1797275950549550,"ts_ns":1797275950549550000,"schema":"loja","table":"produtos","txId":950,"lsn":30472296,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275951013,"ts_us":1797275951013128,"ts_ns":1797275951013128013}',
    op: 'u',
    bytes: 556,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
];

export const postServerComparar: ComparacaoServer = {
  produtoId: 7,
  kafka: {
    id: 'lab.loja.produtos-0-313',
    topico: 'lab.loja.produtos',
    particao: 0,
    offset: 313,
    timestamp: '2026-12-14T19:19:22.780Z',
    formato: 'ENVELOPE',
    chave: {
      id: 7,
    },
    op: 'u',
    before: null,
    after: {
      id: 7,
      sku: 'SKU-CANECA-2',
      nome: 'Caneca térmica',
      preco: '41.90',
      estoque: 34,
    },
    source: {
      conector: 'lab',
      lsn: 30476288,
      lsnTexto: '0/1D10800',
      txId: 961,
      schema: 'loja',
      tabela: 'produtos',
      snapshot: 'false',
      tsMs: 1797275962465,
    },
    tsMs: 1797275962714,
    headers: {
      '__debezium.context.connectorLogicalName': 'lab',
      '__debezium.context.taskId': '0',
      '__debezium.context.connectorName': 'postgresql',
      '__debezium.context.runId': '01a275e9-98e4-71b5-a401-d887238939a1',
    },
    bytes: 2956,
    schemas: true,
    cru: '{"schema":{"type":"struct","fields":[{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"sku"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"preco"},{"type":"int32","optional":false,"default":0,"field":"estoque"}],"optional":true,"name":"lab.loja.produtos.Value","field":"before"},{"type":"struct","fields":[{"type":"int32","optional":false,"default":0,"field":"id"},{"type":"string","optional":false,"field":"sku"},{"type":"string","optional":false,"field":"nome"},{"type":"string","optional":false,"field":"preco"},{"type":"int32","optional":false,"default":0,"field":"estoque"}],"optional":true,"name":"lab.loja.produtos.Value","field":"after"},{"type":"struct","fields":[{"type":"string","optional":false,"field":"version"},{"type":"string","optional":false,"field":"connector"},{"type":"string","optional":false,"field":"name"},{"type":"int64","optional":false,"field":"ts_ms"},{"type":"string","optional":true,"name":"io.debezium.data.Enum","version":1,"parameters":{"allowed":"true,first,first_in_data_collection,last_in_data_collection,last,false,incremental"},"default":"false","field":"snapshot"},{"type":"string","optional":false,"field":"db"},{"type":"string","optional":true,"field":"sequence"},{"type":"int64","optional":true,"field":"ts_us"},{"type":"int64","optional":true,"field":"ts_ns"},{"type":"string","optional":false,"field":"schema"},{"type":"string","…',
    chamada: {
      alvo: 'KAFKA',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.produtos --from-beginning --formatter-property print.key=true',
      metodo: 'EVENTO',
      caminho: 'lab.loja.produtos-0',
      status: null,
      duracaoMs: 0.0,
      identidade: 'consumer lab-cdc-sse',
      cabecalhos: ['offset 313', 'chave: {id=7}', 'op: u', 'lsn: 0/1D10800 · txId 961'],
      corpo: null,
      resposta: 'op=u (2956 bytes)',
      erro: null,
    },
  },
  valkey: {
    id: '1797275962798-0',
    instante: '2026-12-14T15:19:22.798-04:00',
    chave: '{"id":7}',
    valor:
      '{"before":null,"after":{"id":7,"sku":"SKU-CANECA-2","nome":"Caneca térmica","preco":"41.90","estoque":34},"source":{"version":"3.7.1.Final","connector":"postgresql","name":"lab-server","ts_ms":1797275962465,"snapshot":"false","db":"loja","sequence":"[\\"30475416\\",\\"30476288\\"]","ts_us":1797275962465441,"ts_ns":1797275962465441000,"schema":"loja","table":"produtos","txId":961,"lsn":30476288,"xmin":null,"origin":null,"origin_lsn":null},"transaction":null,"op":"u","ts_ms":1797275962714,"ts_us":1797275962714917,"ts_ns":1797275962714917171}',
    op: 'u',
    bytes: 542,
    campos: [
      'key',
      'value',
      '__DEBEZIUM.CONTEXT.CONNECTORNAME',
      '__DEBEZIUM.CONTEXT.CONNECTORLOGICALNAME',
      '__DEBEZIUM.CONTEXT.TASKID',
      '__DEBEZIUM.CONTEXT.RUNID',
    ],
  },
  bytesKafka: 2956,
  bytesValkey: 542,
};

export const getFalhas: EstadoFalhas = {
  lsnAtual: '0/1D108D8',
  slots: [
    {
      nome: 'lab_loja',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6510,
      restartLsn: '0/1D07A00',
      confirmadoLsn: '0/1D101C8',
      walRetidoBytes: 36568,
      walRetido: '36 kB',
      walStatus: 'reserved',
      dono: 'conector lab-loja',
    },
    {
      nome: 'lab_outbox',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 6515,
      restartLsn: '0/1C87E10',
      confirmadoLsn: '0/1CFAEE8',
      walRetidoBytes: 559816,
      walRetido: '547 kB',
      walStatus: 'reserved',
      dono: 'conector lab-outbox',
    },
    {
      nome: 'lab_server',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 85,
      restartLsn: '0/1D0EE70',
      confirmadoLsn: '0/1D10498',
      walRetidoBytes: 6760,
      walRetido: '6,6 kB',
      walStatus: 'reserved',
      dono: 'Debezium Server',
    },
    {
      nome: 'lab_transformado',
      plugin: 'pgoutput',
      ativo: true,
      pidAtivo: 7003,
      restartLsn: '0/1D07540',
      confirmadoLsn: '0/1D076B8',
      walRetidoBytes: 37784,
      walRetido: '37 kB',
      walStatus: 'reserved',
      dono: 'conector lab-transformado',
    },
  ],
  connectDisponivel: true,
  conectores: [
    {
      nome: 'lab-loja',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_loja',
      topicoPrefixo: 'lab',
    },
    {
      nome: 'lab-outbox',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_outbox',
      topicoPrefixo: 'lab-outbox',
    },
    {
      nome: 'lab-transformado',
      estado: 'RUNNING',
      tarefas: [
        {
          id: 0,
          estado: 'RUNNING',
          trace: null,
        },
      ],
      tipo: 'source',
      slot: 'lab_transformado',
      topicoPrefixo: 'lab-transformado',
    },
  ],
  heartbeatMs: 10000,
  maxSlotWalKeepSize: '-1',
  amostradoEm: '2026-12-14T15:19:23-04:00',
};

export const getConsoleBloqueios: Bloqueio[] = [
  {
    alvo: 'CONNECT',
    regra: 'DELETE /connectors/<fora de lab->',
    motivo: 'Só os conectores do lab podem ser apagados pelo console',
    alternativa: 'Apague os conectores lab-* (Recriar na tela Início os registra de novo)',
  },
  {
    alvo: 'POSTGRES',
    regra: 'DROP DATABASE',
    motivo: 'Apagaria o banco do lab (ou outro) inteiro',
    alternativa: 'docker compose down -v e docker compose up -d recriam tudo do zero',
  },
  {
    alvo: 'POSTGRES',
    regra: 'ALTER SYSTEM',
    motivo: 'Muda o postgresql.auto.conf e sobrevive a restarts, escondido da config versionada',
    alternativa: 'Edite postgres/postgresql.conf e rode docker compose restart postgres',
  },
  {
    alvo: 'POSTGRES',
    regra: 'pg_drop_replication_slot fora de lab_ (e lab_server)',
    motivo:
      'O slot lab_server é do Debezium Server: apagá-lo perde a posição e o servidor refaz o snapshot',
    alternativa: 'Apague só slots lab_* dos conectores (ou use Recriar na tela Início)',
  },
  {
    alvo: 'POSTGRES',
    regra: 'DROP ROLE',
    motivo: 'Os conectores e o backend dependem de lab_cdc e lab_admin',
    alternativa: 'Crie um papel novo para experimentar (CREATE ROLE ...)',
  },
  {
    alvo: 'POSTGRES',
    regra: 'pg_terminate_backend',
    motivo: 'Derruba conexões de outros (inclusive o walsender dos conectores)',
    alternativa: 'Pause ou pare o conector na tela Conectores',
  },
  {
    alvo: 'POSTGRES',
    regra: 'COPY ... PROGRAM',
    motivo: 'Executa comandos do sistema operacional dentro do container do banco',
    alternativa: 'COPY ... TO STDOUT ou um SELECT',
  },
];

export const postConsoleConnect: RespostaConnect = {
  status: 200,
  corpo:
    '{"name":"lab-loja","connector":{"state":"RUNNING","worker_id":"172.18.0.6:8083","version":"3.7.1.Final"},"tasks":[{"id":0,"state":"RUNNING","worker_id":"172.18.0.6:8083","version":"3.7.1.Final"}],"type":"source"}',
  json: true,
};

export const postConsoleSql: RespostaSql = {
  tabela: {
    colunas: ['slot_name', 'plugin', 'active'],
    linhas: [
      {
        slot_name: 'lab_loja',
        plugin: 'pgoutput',
        active: true,
      },
      {
        slot_name: 'lab_outbox',
        plugin: 'pgoutput',
        active: true,
      },
      {
        slot_name: 'lab_server',
        plugin: 'pgoutput',
        active: true,
      },
      {
        slot_name: 'lab_transformado',
        plugin: 'pgoutput',
        active: true,
      },
    ],
    linhasAfetadas: null,
    truncado: false,
    avisos: [],
  },
};

export const getFalhasConferencia: Conferencia = {
  topico: 'lab.loja.produtos',
  lsnInicial: 30470344,
  lsnFinal: 30471192,
  eventosNoIntervalo: 5,
  unicos: 5,
  duplicados: 0,
  exemplos: [],
};

export const CHAMADA_EXEMPLO: Chamada = {
  alvo: 'CONNECT',
  cli: 'curl -s http://localhost:28083/connectors/lab-loja/config',
  metodo: 'GET',
  caminho: '/connectors/lab-loja/config',
  status: 200,
  duracaoMs: 7.3,
  identidade: 'anônimo',
  cabecalhos: ['← content-type: application/json'],
  corpo: null,
  resposta:
    '{"connector.class":"io.debezium.connector.postgresql.PostgresConnector","publication.autocreate.mode":"disabled","database.user":"lab_cdc","database.dbname":"loja","slot.name":"lab_loja","slot.drop.on.stop":"false","tasks.max":"1","publication.name":"lab_loja","heartbeat.interval.ms":"10000","database.port":"5432","plugin.name":"pgoutput","tombstones.on.delete":"true","topic.prefix":"lab","decimal.handling.mode":"string","database.hostname":"postgres","database.password":"lab_••••","signal.data.collection":"loja.debezium_signal","name":"lab-loja","table.include.list":"loja.clientes,loja.produtos,loja.pedidos,loja.itens_pedido","snapshot.mode":"initial"}',
  erro: null,
};

/** "MÉTODO /caminho" (sem query) → dados. */
export const RESPOSTAS: Record<string, unknown> = {
  'GET /v1/sistema/saude': getSistemaSaude,
  'GET /v1/sistema/status': getSistemaStatus,
  'POST /v1/sistema/preparar': postSistemaPreparar,
  'GET /v1/sistema/credenciais': getSistemaCredenciais,
  'POST /v1/wal/espiao': postWalEspiao,
  'PUT /v1/eventos/produtos/7': putProduto,
  'GET /v1/wal': getWal,
  'POST /v1/wal/espiao/espiar': postWalEspiar,
  'POST /v1/wal/espiao/consumir': postWalConsumir,
  'DELETE /v1/wal/espiao': deleteWalEspiao,
  'GET /v1/conectores': getConectores,
  'GET /v1/conectores/lab-loja': getConectorLoja,
  'GET /v1/conectores/lab-loja/offsets': getConectorLojaOffsets,
  'POST /v1/eventos/clientes': postCliente,
  'GET /v1/eventos/clientes': getClientes,
  'GET /v1/eventos/produtos': getProdutos,
  'GET /v1/eventos/identidade': getIdentidade,
  'GET /v1/eventos/recentes': getRecentesClientes,
  'GET /v1/eventos/topicos': getTopicosCdc,
  'POST /v1/eventos/lote': postLote,
  'GET /v1/snapshot': getSnapshot,
  'POST /v1/snapshot/incremental': postSnapshotIncremental,
  'GET /v1/snapshot/analise': getSnapshotAnalise,
  'GET /v1/transformacoes': getTransformacoes,
  'POST /v1/transformacoes/comparar': postTransformacoesComparar,
  'POST /v1/outbox/pedidos': postOutboxPedido,
  'GET /v1/outbox': getOutbox,
  'GET /v1/schema': getSchema,
  'GET /v1/schema/ddl': getSchemaDdl,
  'GET /v1/server': getServer,
  'GET /v1/server/streams/lab-server.loja.produtos': getServerStream,
  'POST /v1/server/comparar': postServerComparar,
  'GET /v1/falhas': getFalhas,
  'GET /v1/console/bloqueios': getConsoleBloqueios,
  'POST /v1/console/connect': postConsoleConnect,
  'POST /v1/console/sql': postConsoleSql,
  'GET /v1/falhas/conferencia': getFalhasConferencia,
};
