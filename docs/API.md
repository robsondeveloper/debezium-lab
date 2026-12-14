# Debezium Lab — contrato da API REST

Backend Quarkus em `http://localhost:29080`. Todos os recursos ficam sob **`/v1`**: `/v1/conectores` é o backend
(porta 29080). O `caminho` de cada `Chamada` mostrada no terminal é o endereço **na tecnologia**: `loja/clientes`
(banco/tabela no Postgres), `/connectors/lab-loja/status` (API REST do Kafka Connect), `lab.loja.clientes-0`
(tópico-partição no Kafka) ou `lab-server.loja.produtos` (chave do stream no Valkey). Swagger e health check do
backend ficam em `http://localhost:29080/q/...`.

O backend fala com quatro sistemas, cada um com um **ponto único de instrumentação**:

| Cliente | Para quê | Instrumentação |
|---|---|---|
| JDBC puro (`org.postgresql:postgresql` + Agroal) | DML do domínio, outbox feito à mão, slots, publications, `REPLICA IDENTITY`, sinais, console SQL | `shared/postgres/ExecutorSql` |
| `java.net.http.HttpClient` | API REST do Kafka Connect (porta 8083 no container, 28083 no host) e o health do Debezium Server | `shared/http/HttpInstrumentado` |
| `org.apache.kafka:kafka-clients` 4.4.0 (`KafkaConsumer`, `KafkaProducer`) | consumidor de CDC (SSE), leitura de tópicos inteiros, produtor do *dual write* | `shared/kafka/`: `ConsumidorInstrumentado`, `ProdutorInstrumentado` |
| `quarkus-redis-client` (`RedisDataSource.execute`) | `XRANGE`, `XREVRANGE`, `XLEN`, `XINFO STREAM`, `HGETALL` no Valkey | `shared/valkey/ValkeyInstrumentado` |

O **consumidor de CDC** roda numa thread do backend desde a subida: lê todos os tópicos `lab.*` e
`lab-transformado.*` (descobre os tópicos novos a cada 3 s), separa cada registro em chave, `before`, `after`,
`source` e `op`, guarda os últimos 200 eventos de cada tópico e entrega os novos pelo SSE de `/v1/eventos/fluxo`.

## Envelope didático

Toda resposta de sucesso vem embrulhada em `Resultado<T>`:

```jsonc
{
  "dados": { /* T */ },
  "chamadas": [ /* Chamada[] — na ordem em que aconteceram */ ],
  "duracaoMs": 14.7            // duração total da requisição no backend
}
```

```jsonc
// POSTGRES: um comando SQL (JDBC)
{
  "alvo": "POSTGRES",
  "cli": "docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c \"UPDATE loja.produtos SET preco = 41.90 WHERE id = 7 RETURNING *\"",
  "metodo": "SQL",
  "caminho": "loja/produtos",       // banco/tabela principal do comando
  "status": null,                   // SQL não tem status; linhas afetadas vão em "resposta"
  "duracaoMs": 2.3,
  "identidade": "lab_admin",
  "cabecalhos": [],                 // avisos do servidor (NOTICE) e o SQLSTATE dos erros
  "corpo": "UPDATE loja.produtos SET preco = 41.90 WHERE id = 7 RETURNING *",
  "resposta": "1 linha\nid | sku | nome | preco | estoque\n7 | SKU-CANECA-2 | Caneca de cerâmica M | 41.90 | 54",
  "erro": null
}
// CONNECT: API REST do Kafka Connect
{
  "alvo": "CONNECT", "metodo": "PUT", "caminho": "/connectors/lab-loja/config", "status": 201, "identidade": "anônimo",
  "cli": "curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-loja/config -d '{\"connector.class\":\"io.debezium.connector.postgresql.PostgresConnector\",\"database.password\":\"lab_••••\",...}'",
  "cabecalhos": ["Content-Type: application/json", "← content-type: application/json"],
  "corpo": "{\"connector.class\":\"io.debezium.connector.postgresql.PostgresConnector\",\"database.password\":\"lab_••••\",...}",
  "resposta": "{\"name\":\"lab-loja\",\"config\":{...},\"tasks\":[],\"type\":\"source\"}", ... }
// KAFKA: leitura de um tópico (um poll que devolveu registros vira UMA chamada Fetch)
{
  "alvo": "KAFKA", "metodo": "Fetch", "caminho": "lab.loja.produtos", "status": 0, "identidade": "consumer lab-leitor",
  "cli": "docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.produtos --from-beginning --formatter-property print.key=true --timeout-ms 5000",
  "cabecalhos": ["lab.loja.produtos-0: 112 registros (offsets 0–111)"], "resposta": "112 registros", ... }
// KAFKA: evento entregue pelo consumidor de CDC (só no fluxo SSE, dentro de EventoCdc.chamada)
{ "alvo": "KAFKA", "metodo": "EVENTO", "caminho": "lab.loja.clientes-0", "status": null, "identidade": "consumer lab-cdc-sse",
  "cli": "docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning --formatter-property print.key=true", ... }
// KAFKA: Produce do modo dual write (módulo 7)
{ "alvo": "KAFKA", "metodo": "Produce", "caminho": "lab.outbox.pedido-0", "status": 0, "identidade": "producer lab-dual-write",
  "cli": "echo '31|{\"pedidoId\":31,...}' | docker exec -i debezium-lab-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:19092 --topic lab.outbox.pedido --reader-property parse.key=true --reader-property key.separator='|'", ... }
// VALKEY: comando RESP
{ "alvo": "VALKEY", "metodo": "XREVRANGE", "caminho": "lab-server.loja.produtos", "status": null, "identidade": "default",
  "cli": "docker exec -it debezium-lab-valkey valkey-cli XREVRANGE lab-server.loja.produtos + - COUNT 10",
  "resposta": "10 entradas", ... }
// SERVER: health do Debezium Server (Quarkus, só na rede interna)
{ "alvo": "SERVER", "metodo": "GET", "caminho": "/q/health", "status": 200, "identidade": "anônimo",
  "cli": "docker exec -it debezium-lab-debezium-server curl -s http://localhost:8080/q/health", ... }
```

| Alvo | `metodo` | `caminho` | `status` | `cli` |
|---|---|---|---|---|
| `POSTGRES` | `SQL` | `loja` ou `loja/<tabela>` | `null` | `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "..."` |
| `CONNECT` | verbo HTTP | `/connectors/...` (path + query) | status HTTP | `curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-loja/config -d '...'` |
| `KAFKA` | `Fetch`, `ListOffsets`, `Metadata`, `Produce`, `EVENTO` (SSE) | `tópico` ou `tópico-partição` | código de erro do protocolo (`0` = NONE); `null` em `EVENTO` | `docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-*.sh --bootstrap-server localhost:19092 ...` |
| `VALKEY` | comando RESP (`XRANGE`, `XREVRANGE`, `XLEN`, `XINFO STREAM`, `HGETALL`, `SCAN`) | chave | `null` | `docker exec -it debezium-lab-valkey valkey-cli XRANGE <chave> - +` |
| `SERVER` | verbo HTTP | `/q/health` | status HTTP | `docker exec -it debezium-lab-debezium-server curl -s http://localhost:8080/q/health` |

- A CLI do Kafka roda **dentro** do container `kafka` e usa o listener INTERNAL (`localhost:19092`): é o mesmo
  broker que o host vê em `localhost:29095`. Na 4.4, `--property` está obsoleto: a CLI usa `--formatter-property`
  (consumidor) e `--reader-property` (produtor).
- Em laços (20 `UPDATE`s), o terminal mostra as 8 primeiras chamadas iguais (mesmo alvo, método e caminho) e uma
  linha-resumo `… mais N chamadas SQL iguais` (`cli` = `null`). Chamadas com erro sempre entram.

### Mascaramento

- **`database.password`** nas configs de conector: a API do Connect devolve a senha do banco **em claro** em
  `GET /connectors/<nome>` e `/config`. O terminal, a CLI equivalente e os `dados` mostram os 4 primeiros
  caracteres + `••••` (`lab_••••`; menos de 8 caracteres: `••••`). Em produção, a config referencia um segredo
  externo por um `ConfigProvider` (`${file:...}`, `${vault:...}` com o OpenBao) e a API do Connect fica protegida.
- Senhas em SQL (`PASSWORD '...'`) e campos `password`/`senha`/`secret`/`token` em JSON também são mascarados.
- `corpo` e `resposta` truncados em 4.000 caracteres, com o sufixo `… (+N caracteres)`.

### Erros

```jsonc
{ "status": 409, "mensagem": "O Kafka Connect recusou PUT /connectors/lab-loja/offsets (HTTP 400): Connectors must be in the STOPPED state ...", "chamadas": [ /* até o erro */ ] }
```

| Situação | Status |
|---|---|
| Validação (Bean Validation) | 400 — formato padrão do Quarkus (`violations[]`), sem `chamadas` |
| SQL inválido (`42xxx`), config de conector inválida (Connect 400) | 400 |
| Conflito: chave duplicada (`23505`), FK (`23503`), slot já existe (`42710`), conector em estado errado (Connect 409, ou 400 nas operações de offset) | 409 |
| Bloqueio do console | 403, com a explicação e a alternativa |
| Não existe: conector (Connect 404), linha, slot `lab_espiar` | 404 |
| Postgres, Kafka Connect, Kafka, Valkey ou Debezium Server fora do ar | 503, com mensagem que orienta o aluno (`docker compose start <serviço>`) |
| Timeout (Connect que não responde, espera de evento esgotada) | 504 |

Datas em ISO-8601. **LSN** aparece nos dois formatos: texto do Postgres (`0/1C14DD8`) e número (`29445592`, o que o
Debezium grava em `source.lsn`). Tamanhos de WAL em bytes (`walRetidoBytes`) e já formatados (`walRetido`: `"16 MB"`).

---

## Tipos comuns

```ts
type SituacaoPasso = 'CRIADO' | 'JA_EXISTIA' | 'ATUALIZADO';
type EstadoConector = 'RUNNING' | 'PAUSED' | 'STOPPED' | 'FAILED' | 'UNASSIGNED' | 'RESTARTING';
type Op = 'c' | 'u' | 'd' | 'r' | 't' | 'm';      // create, update, delete, read (snapshot), truncate, message
type Formato = 'ENVELOPE' | 'PLANO' | 'OUTBOX' | 'TOMBSTONE';

interface Tabela {                   // resultado de um SQL
  colunas: string[];
  linhas: Record<string, unknown>[];
  linhasAfetadas: number | null;     // INSERT/UPDATE/DELETE
  truncado: boolean;                 // mais linhas que o limite (200)
  avisos: string[];                  // NOTICE/INFO do servidor
}
interface Slot {                     // pg_replication_slots + WAL retido
  nome: string;                      // lab_loja, lab_outbox, lab_transformado, lab_server, lab_espiar
  plugin: string;                    // pgoutput | test_decoding
  ativo: boolean;                    // há um consumidor conectado agora
  pidAtivo: number | null;
  restartLsn: string | null;         // o WAL a partir daqui é retido
  confirmadoLsn: string | null;      // confirmed_flush_lsn: até onde o consumidor confirmou
  walRetidoBytes: number;            // pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)
  walRetido: string;                 // "16 MB"
  walStatus: string | null;          // reserved | extended | unreserved | lost
  dono: string;                      // "conector lab-loja", "Debezium Server", "módulo 2 (espião)", "desconhecido"
}
interface TarefaConector { id: number; estado: EstadoConector; trace: string | null; }
interface ConectorResumo {
  nome: string;                      // lab-loja | lab-outbox | lab-transformado (ou outro criado no console)
  estado: EstadoConector | null;     // null = sem status (acabou de ser criado)
  tarefas: TarefaConector[];
  tipo: string;                      // source | sink
  slot: string | null;               // slot.name da config
  topicoPrefixo: string | null;      // topic.prefix da config
}
interface EventoCdc {                // um registro de um tópico de CDC, já separado
  id: string;                        // "lab.loja.clientes-0-41" (tópico-partição-offset)
  topico: string; particao: number; offset: number;
  timestamp: string;                 // ISO-8601 do registro no Kafka
  formato: Formato;                  // ENVELOPE (before/after/source/op), PLANO (unwrap), OUTBOX (EventRouter), TOMBSTONE
  chave: unknown;                    // JSON da chave ({"id": 7}) ou texto
  op: Op | null;
  before: Record<string, unknown> | null;
  after: Record<string, unknown> | null;   // OUTBOX: o payload; PLANO: a linha achatada
  source: FonteEvento | null;
  tsMs: number | null;               // ts_ms do evento (quando o Debezium processou)
  headers: Record<string, string>;
  bytes: number;                     // tamanho do valor em bytes (0 no tombstone)
  schemas: boolean;                  // o valor veio no envelope {"schema":..., "payload":...} do JsonConverter
  cru: string | null;                // valor JSON cru (truncado em 4.000)
  chamada: Chamada | null;           // só no SSE: a entrega (metodo EVENTO)
}
interface FonteEvento {              // bloco "source" do envelope
  conector: string;                  // topic.prefix (lab, lab-server, lab-transformado)
  lsn: number | null;
  lsnTexto: string | null;           // "0/1C14DD8"
  txId: number | null;
  schema: string | null; tabela: string | null;
  snapshot: string | null;           // "false" | "true" | "first" | "last" | "first_in_data_collection" | "incremental" ...
  tsMs: number | null;               // quando a transação foi commitada no banco
}
interface Remocao { nome: string; removido: boolean; }
interface Cliente { id: number; nome: string; email: string; cidade: string; criadoEm: string; }
interface Produto { id: number; sku: string; nome: string; preco: string; estoque: number; }
```

---

## Sistema — `/v1/sistema` (módulo 1)

### `GET /v1/sistema/saude` → `Resultado<Saude>`

Nunca falha; o frontend chama em silêncio a cada 15 s (`SELECT 1`, `GET /connectors?expand=status`,
`GET /q/health` do Debezium Server, `PING` no Valkey). As chamadas são silenciosas (`chamadas: []`).

```jsonc
{ "estado": "ATIVO",            // ATIVO (tudo no ar, lab-loja e lab-outbox RUNNING) | DEGRADADO | INDISPONIVEL (Postgres fora)
  "versao": "Debezium 3.7.1.Final", "latenciaMs": 6.2,
  "detalhe": "Postgres, Connect (3 conectores RUNNING), Debezium Server UP e Valkey no ar" }
```

### `GET /v1/sistema/status` → `Resultado<Status>`

Visão do pipeline para a tela Início: `GET /`, `GET /connector-plugins`, `GET /connectors?expand=status&expand=info`,
`SELECT ... FROM pg_replication_slots`, `pg_publication_tables`, `SHOW wal_level`, `GET /q/health`, `SCAN` no Valkey.

```jsonc
{
  "versaoDebezium": "3.7.1.Final", "versaoConnect": "4.3.1", "versaoPostgres": "18.7",
  "walLevel": "logical", "lsnAtual": "0/1C2A3F0",
  "componentes": [
    { "nome": "Postgres", "estado": "ATIVO", "detalhe": "loja · wal_level=logical" },
    { "nome": "Kafka Connect", "estado": "ATIVO", "detalhe": "worker 4.3.1, 3 conectores" },
    { "nome": "Debezium Server", "estado": "ATIVO", "detalhe": "health UP" },
    { "nome": "Valkey", "estado": "ATIVO", "detalhe": "2 streams do Debezium Server" }
  ],
  "plugins": [ { "classe": "io.debezium.connector.postgresql.PostgresConnector", "tipo": "source", "versao": "3.7.1.Final" } ],
  "conectores": [ /* ConectorResumo[] */ ],
  "slots": [ /* Slot[] */ ],
  "publications": [ { "nome": "lab_loja", "tabelas": ["loja.clientes", "loja.produtos", "loja.pedidos", "loja.itens_pedido", "loja.debezium_signal"] } ],
  "topicos": [ { "nome": "lab.loja.clientes", "mensagens": 23 } ]   // tópicos de CDC (lab.* e lab-transformado.*), offset final
}
```

`componentes[].estado`: `ATIVO` | `INDISPONIVEL`.

### `POST /v1/sistema/preparar` → `Resultado<Preparacao>`

Idempotente. Passos: conferir `wal_level=logical`; `CREATE PUBLICATION lab_loja` (clientes, produtos, pedidos,
itens_pedido, debezium_signal), `lab_outbox` (outbox) e `lab_transformado` (clientes) explícitas, como
`lab_admin`; `ALTER TABLE ... REPLICA IDENTITY FULL` em `clientes` e `DEFAULT` em `produtos`; registrar (ou
reconciliar) os conectores `lab-loja`, `lab-outbox` e `lab-transformado` com `PUT /connectors/<nome>/config`
(`ATUALIZADO` quando a config do Connect difere da do lab, por exemplo depois do módulo 6).

```jsonc
{ "passos": [
  { "descricao": "wal_level = logical (decodificação lógica habilitada)", "situacao": "JA_EXISTIA" },
  { "descricao": "Publication lab_loja (loja.clientes, loja.produtos, loja.pedidos, loja.itens_pedido, loja.debezium_signal)", "situacao": "CRIADO" },
  { "descricao": "REPLICA IDENTITY FULL em loja.clientes", "situacao": "ATUALIZADO" },
  { "descricao": "Conector lab-loja (slot lab_loja, tópicos lab.loja.*)", "situacao": "CRIADO" }
] }
```

### `POST /v1/sistema/recriar` → `Resultado<Preparacao>`

Apaga só o que é do lab e prepara de novo. Para cada conector `lab-*`: `PUT /connectors/<nome>/stop`,
`DELETE /connectors/<nome>/offsets` (KIP-875: apagar o conector **não** apaga os offsets em `lab-connect-offsets`;
um conector novo com o mesmo nome continuaria de onde o antigo parou, sem snapshot) e `DELETE /connectors/<nome>`.
Depois espera os slots ficarem inativos e roda `pg_drop_replication_slot` nos slots `lab_*` (inclusive
`lab_espiar`; **nunca** `lab_server`, que é do Debezium Server); `DROP PUBLICATION` das publications do lab (menos
`lab_server_pub`); remove a coluna `telefone` (módulo 8) se existir; esvazia a tabela de sinais; apaga os tópicos
`lab.*`, `lab-transformado.*` e `__debezium-heartbeat.lab`; por fim o `preparar` (o snapshot inicial roda de novo).

### `GET /v1/sistema/credenciais` → `Resultado<Credenciais>`

```jsonc
{
  "enderecos": [ { "nome": "API REST do Kafka Connect", "url": "http://localhost:28083" } ],
  "usuarios": [ { "usuario": "lab_admin", "senha": "lab_admin_senha", "papel": "superusuário do banco loja (backend, console)" },
                { "usuario": "lab_cdc", "senha": "lab_cdc_senha", "papel": "REPLICATION + SELECT (conectores e Debezium Server)" } ],
  "comandos": [ "docker exec -it debezium-lab-postgres psql -U lab_admin -d loja", "curl -s 'http://localhost:28083/connectors?expand=status'" ],
  "observacao": "Senhas fixas de estudo ..."
}
```

---

## Decodificação lógica — `/v1/wal` (módulo 2)

### `GET /v1/wal` → `Resultado<EstadoWal>`

`SHOW wal_level`, `pg_current_wal_lsn()`, `pg_walfile_name(...)` e os slots com o WAL retido de cada um.

```jsonc
{ "walLevel": "logical", "lsnAtual": "0/1C2A3F0", "lsnAtualNumero": 29533168, "segmentoAtual": "000000010000000000000001",
  "slots": [ /* Slot[] */ ], "espiaoExiste": false }
```

### `POST /v1/wal/espiao` → `Resultado<Slot>`

`SELECT * FROM pg_create_logical_replication_slot('lab_espiar', 'test_decoding')`. 409 se já existir.

### `POST /v1/wal/espiao/espiar` → `Resultado<LeituraWal>`

`pg_logical_slot_peek_changes('lab_espiar', NULL, 50)`: lê **sem consumir** (o slot não avança).

### `POST /v1/wal/espiao/consumir` → `Resultado<LeituraWal>`

`pg_logical_slot_get_changes('lab_espiar', NULL, 50)`: lê e **consome** (o slot avança e o WAL é liberado).

```jsonc
{ "modo": "PEEK",                   // PEEK | GET
  "mudancas": [ { "lsn": "0/1C2A1B8", "xid": 812, "dados": "BEGIN 812" },
                { "lsn": "0/1C2A1B8", "xid": 812, "dados": "table loja.produtos: UPDATE: id[integer]:7 sku[text]:'SKU-CANECA-2' ... preco[numeric]:41.90 estoque[integer]:55" },
                { "lsn": "0/1C2A2E0", "xid": 812, "dados": "COMMIT 812" } ],
  "confirmadoAntes": "0/1C2A000", "confirmadoDepois": "0/1C2A000" }   // GET: o depois avança
```

### `DELETE /v1/wal/espiao` → `Resultado<Remocao>`

`SELECT pg_drop_replication_slot('lab_espiar')` (`removido: false` se não existia).

---

## Conectores — `/v1/conectores` (módulo 3)

`{nome}` segue `^lab-[a-z0-9-]{1,40}$`.

### `GET /v1/conectores` → `Resultado<ConectorResumo[]>`

`GET /connectors?expand=status&expand=info`.

### `GET /v1/conectores/{nome}` → `Resultado<DetalheConector>`

`GET /connectors/{nome}`, `GET /connectors/{nome}/status`, `GET /connectors/{nome}/topics`.

```jsonc
{ "resumo": { /* ConectorResumo */ },
  "config": [ { "chave": "plugin.name", "valor": "pgoutput", "explicacao": "Plugin de decodificação lógica embutido no Postgres 10+" },
              { "chave": "database.password", "valor": "lab_••••", "explicacao": "A API devolve a senha em claro: ..." } ],
  "topicos": ["lab.loja.clientes", "lab.loja.produtos"] }
```

### `PUT /v1/conectores/{nome}/pausar` · `PUT .../retomar` · `PUT .../parar` → `Resultado<ConectorResumo>`

`PUT /connectors/{nome}/pause`, `/resume`, `/stop` (o Connect responde 202 e muda de estado em seguida; o backend
espera até 5 s pelo novo estado). `stop` desliga as tarefas e libera o slot, mas mantém a config e os offsets.

### `POST /v1/conectores/{nome}/reiniciar` → `Resultado<ConectorResumo>`

`POST /connectors/{nome}/restart?includeTasks=true&onlyFailed=false`.

### `POST /v1/conectores/{nome}/restaurar` → `Resultado<DetalheConector>`

Reaplica a config do lab (`PUT /connectors/{nome}/config`). Só para `lab-loja`, `lab-outbox` e `lab-transformado`.

### `GET /v1/conectores/{nome}/offsets` → `Resultado<OffsetsConector>`

`GET /connectors/{nome}/offsets` (KIP-875) e o `confirmed_flush_lsn` do slot, para comparar as duas posições.

```jsonc
{ "offsets": [ { "particao": { "server": "lab" },
                 "offset": { "lsn_proc": 29852088, "lsn_commit": 29852088, "lsn": 29852088, "txId": 789, "messageType": "COMMIT" } } ],
  "lsn": "0/1C78D38", "lsnNumero": 29852088,       // offset guardado pelo Connect (lab-connect-offsets)
  "slot": "lab_loja", "slotConfirmado": "0/1C78D38" }   // posição confirmada no Postgres
```

### `DELETE /v1/conectores/{nome}/offsets` → `Resultado<Remocao>`

`DELETE /connectors/{nome}/offsets`: exige o conector **parado** (`STOPPED`; senão 409). Ao retomar, sem offset, o
conector faz o snapshot inicial de novo (`op=r`).

---

## Eventos de mudança — `/v1/eventos` (módulo 4)

### `GET /v1/eventos/fluxo?topicos=lab.loja.clientes,lab.loja.produtos` → `text/event-stream` de `EventoCdc`

SSE: cada linha `data:` é um `EventoCdc` (com `chamada` preenchida). Sem `topicos`, entrega todos os tópicos de
CDC. Só eventos novos: o histórico vem de `/recentes`.

### `GET /v1/eventos/recentes?topico=lab.loja.clientes&quantidade=30` → `Resultado<EventoCdc[]>`

Últimos eventos guardados pelo consumidor de CDC (do mais antigo para o mais novo). Sem chamadas: lê da memória
do backend.

### `GET /v1/eventos/topicos` → `Resultado<TopicoCdc[]>`

`Metadata` + `ListOffsets` dos tópicos de CDC.

```jsonc
[ { "nome": "lab.loja.clientes", "mensagens": 23, "origem": "conector lab-loja" } ]
```

### Clientes e produtos (DML com JDBC; o evento chega pelo SSE)

| Endpoint | SQL | → |
|---|---|---|
| `GET /v1/eventos/clientes` | `SELECT ... ORDER BY id DESC LIMIT 20` | `Resultado<Cliente[]>` |
| `POST /v1/eventos/clientes` `{ nome, email, cidade }` | `INSERT ... RETURNING *` | `Resultado<Cliente>` |
| `PUT /v1/eventos/clientes/{id}` `{ nome, email, cidade }` | `UPDATE ... RETURNING *` | `Resultado<Cliente>` |
| `DELETE /v1/eventos/clientes/{id}` | `DELETE ...` (409 se tiver pedidos) | `Resultado<Remocao>` |
| `GET /v1/eventos/produtos` | `SELECT ... ORDER BY id LIMIT 60` | `Resultado<Produto[]>` |
| `POST /v1/eventos/produtos` `{ sku, nome, preco, estoque }` | `INSERT ... RETURNING *` | `Resultado<Produto>` |
| `PUT /v1/eventos/produtos/{id}` `{ nome, preco, estoque }` | `UPDATE ... RETURNING *` | `Resultado<Produto>` |
| `DELETE /v1/eventos/produtos/{id}` | `DELETE ...` (409 se estiver em pedidos) | `Resultado<Remocao>` |

`preco` é texto decimal (`"41.90"`, até 2 casas). `sku` segue `^SKU-[A-Z0-9-]{1,30}$`.

### `GET /v1/eventos/identidade` → `Resultado<IdentidadeReplica[]>`

`SELECT relname, relreplident FROM pg_class ...` para as tabelas do domínio.

```jsonc
[ { "tabela": "clientes", "modo": "FULL" }, { "tabela": "produtos", "modo": "DEFAULT" } ]   // DEFAULT | FULL | NOTHING | INDEX
```

### `PUT /v1/eventos/identidade/{tabela}` `{ "modo": "FULL" }` → `Resultado<IdentidadeReplica>`

`ALTER TABLE loja.<tabela> REPLICA IDENTITY FULL|DEFAULT`. `tabela`: `clientes`, `produtos`, `pedidos`, `itens_pedido`.

### `POST /v1/eventos/lote` → `Resultado<Lote>`

Gera mudanças em série (uma transação por mudança), para os módulos 2, 3, 5 e 10.

```jsonc
// request
{ "operacao": "ALTERAR_PRODUTOS", "quantidade": 20 }       // ALTERAR_PRODUTOS (estoque + 1) | INSERIR_CLIENTES
// dados
{ "operacao": "ALTERAR_PRODUTOS", "quantidade": 20, "tabela": "loja.produtos", "topico": "lab.loja.produtos",
  "ids": [7, 12, 3], "lsnInicial": "0/1C2A3F0", "lsnInicialNumero": 29533168, "lsnFinal": "0/1C2B000", "lsnFinalNumero": 29536256 }
```

---

## Snapshot — `/v1/snapshot` (módulo 5)

### `GET /v1/snapshot` → `Resultado<EstadoSnapshot>`

Config `snapshot.mode` do `lab-loja` (`GET /connectors/lab-loja/config`), os sinais em `loja.debezium_signal` e
as linhas de cada tabela.

```jsonc
{ "modoConfigurado": "initial",
  "modos": [ { "modo": "initial", "descricao": "Foto das tabelas na primeira subida (op=r), depois streaming" } ],
  "sinais": [ { "id": "sinal-3f9a", "tipo": "execute-snapshot", "dados": "{\"data-collections\":[\"loja.produtos\"],\"type\":\"incremental\"}" },
              { "id": "238b...-open", "tipo": "snapshot-window-open", "dados": "{...}" } ],
  "tabelas": [ { "tabela": "loja.produtos", "linhas": 50 }, { "tabela": "loja.clientes", "linhas": 21 } ] }
```

### `POST /v1/snapshot/incremental` → `Resultado<SinalSnapshot>`

`INSERT INTO loja.debezium_signal (id, type, data) VALUES ('sinal-…', 'execute-snapshot', '{"data-collections":["loja.produtos"],"type":"incremental"}')`.
Com `alterarDurante`, faz 10 `UPDATE`s em produtos logo depois do sinal (enquanto as janelas são lidas).

```jsonc
// request
{ "tabela": "loja.produtos", "alterarDurante": true }      // loja.produtos | loja.clientes
// dados
{ "sinalId": "sinal-3f9a1c", "tabela": "loja.produtos", "alteracoes": 10, "lsnInicial": "0/1C2A3F0" }
```

### `GET /v1/snapshot/analise?tabela=loja.produtos` → `Resultado<AnaliseTopico>`

Lê o tópico inteiro (`Fetch`) e compara o último estado de cada chave com o banco (`SELECT`).

```jsonc
{ "topico": "lab.loja.produtos", "tabela": "loja.produtos", "eventosLidos": 162,
  "porOp": { "r": 100, "u": 62 }, "incrementais": 50,      // eventos op=r com source.snapshot = "incremental"
  "chaves": 50, "linhasNoBanco": 50,
  "divergencias": [],                                      // [{ chave, banco, topico }] se o último evento não bate com a linha
  "consistente": true }
```

---

## Transformações (SMT) — `/v1/transformacoes` (módulo 6)

### `GET /v1/transformacoes` → `Resultado<EstadoTransformacao>`

```jsonc
{ "conector": { /* ConectorResumo de lab-transformado, ou null */ },
  "mascararEmail": false, "schemasJson": true,
  "smts": [ { "nome": "unwrap", "tipo": "io.debezium.transforms.ExtractNewRecordState", "descricao": "..." },
            { "nome": "semTombstone", "tipo": "org.apache.kafka.connect.transforms.Filter", "descricao": "predicate RecordIsTombstone" },
            { "nome": "rota", "tipo": "org.apache.kafka.connect.transforms.RegexRouter", "descricao": "lab-transformado.loja.(.*) → lab-transformado.$1" } ],
  "topicoOriginal": "lab.loja.clientes", "topicoTransformado": "lab-transformado.clientes" }
```

### `PUT /v1/transformacoes` `{ "mascararEmail": true, "schemasJson": false }` → `Resultado<EstadoTransformacao>`

`PUT /connectors/lab-transformado/config` com `column.mask.with.12.chars=loja.clientes.email` (ou sem) e
`value.converter.schemas.enable`.

### `POST /v1/transformacoes/comparar` `{ "clienteId": 3 }` → `Resultado<ComparacaoSmt>`

Faz um `UPDATE` no cliente (`clienteId` opcional: sem ele, um aleatório) e espera até 15 s o evento nos dois tópicos.

```jsonc
{ "clienteId": 3, "original": { /* EventoCdc */ }, "transformado": { /* EventoCdc */ },
  "bytesOriginal": 1830, "bytesTransformado": 214 }
```

---

## Outbox — `/v1/outbox` (módulo 7)

### `GET /v1/outbox` → `Resultado<EstadoOutbox>`

Últimos pedidos (`SELECT`), linhas da `outbox` e a conciliação com o tópico `lab.outbox.pedido` (lido inteiro).

```jsonc
{ "topico": "lab.outbox.pedido", "linhasOutbox": 4, "eventosNoTopico": 5,
  "pedidos": [ { "id": 31, "clienteId": 4, "total": "229.80", "criadoEm": "2026-12-14T13:40:01-04:00", "eventos": 1 } ],
  "pedidosSemEvento": [29] }        // pedidos que existem no banco e nunca viraram evento (dual write com falha)
```

### `POST /v1/outbox/pedidos` → `Resultado<ResultadoPedido>`

```jsonc
// request
{ "modo": "OUTBOX", "falharAntesDePublicar": true, "rollback": false }   // modo: DUAL_WRITE | OUTBOX
// dados
{ "modo": "OUTBOX", "pedidoId": 32, "pedidoNoBanco": true,
  "destinoEvento": "VIA_CDC",        // PUBLICADO (dual write ok) | PERDIDO (dual write caiu) | VIA_CDC (outbox commitado) | NENHUM (rollback)
  "explicacao": "O processo caiu depois do COMMIT, mas a linha da outbox já está no WAL: o conector lab-outbox publica o evento." }
```

- `DUAL_WRITE`: `BEGIN`; `INSERT` em `pedidos` e `itens_pedido`; `COMMIT`; depois `Produce` direto em
  `lab.outbox.pedido` (header `origem: dual-write`). Com `falharAntesDePublicar`, o `Produce` não acontece.
- `OUTBOX`: `BEGIN`; `INSERT` em `pedidos`, `itens_pedido` e `outbox` (`aggregatetype='pedido'`,
  `type='PedidoCriado'`); `COMMIT` (ou `ROLLBACK` com `rollback: true`). O conector `lab-outbox` lê o WAL e o
  EventRouter publica em `lab.outbox.pedido`, com a chave `aggregateid` e o header `tipoEvento`.

---

## Mudanças de schema — `/v1/schema` (módulo 8)

### `GET /v1/schema` → `Resultado<EstadoSchema>`

```jsonc
{ "colunas": [ { "nome": "id", "tipo": "integer", "nulo": false }, { "nome": "telefone", "tipo": "text", "nulo": true } ],
  "temTelefone": true,
  "ultimoEvento": { /* EventoCdc de lab.loja.clientes, ou null */ },
  "camposNoUltimoEvento": ["id", "nome", "email", "cidade", "criado_em", "telefone"] }
```

### `POST /v1/schema/alteracoes` `{ "acao": "ADICIONAR_TELEFONE" }` → `Resultado<EstadoSchema>`

`ADICIONAR_TELEFONE` (`ALTER TABLE loja.clientes ADD COLUMN telefone text`), `REMOVER_TELEFONE` (`DROP COLUMN`),
`ALTERAR_TIPO_TELEFONE` (`ALTER COLUMN telefone TYPE varchar(20)`).

### `POST /v1/schema/clientes` → `Resultado<Record<string, unknown>>`

`INSERT` de um cliente de exemplo, com `telefone` quando a coluna existe. Devolve a linha inserida.

### `GET /v1/schema/ddl` → `Resultado<BuscaDdl>`

Lê todos os tópicos de CDC procurando um evento de DDL.

```jsonc
{ "topicos": ["lab.loja.clientes", "lab.loja.produtos"], "eventosLidos": 341, "eventosDdl": 0,
  "explicacao": "O fluxo lógico do Postgres não carrega DDL ..." }
```

---

## Debezium Server → Valkey — `/v1/server` (módulo 9)

### `GET /v1/server` → `Resultado<EstadoServer>`

`GET /q/health` do Debezium Server, `SCAN 0 MATCH lab-server.* TYPE stream`, `XINFO STREAM` de cada chave e
`HGETALL metadata:debezium:offsets`.

```jsonc
{ "saude": { "estado": "UP", "checks": [ { "nome": "debezium", "estado": "UP" } ] },   // estado: UP | DOWN | INDISPONIVEL
  "streams": [ { "chave": "lab-server.loja.produtos", "tamanho": 52, "primeiroId": "1797268194677-0",
                 "ultimoId": "1797268301230-0", "grupos": 0 } ],
  "offsets": [ { "campo": "[\"redis\",{\"server\":\"lab-server\"}]", "valor": "{\"lsn\":29445592,...}" } ] }
```

### `GET /v1/server/streams/{chave}?quantidade=10` → `Resultado<EntradaStream[]>`

`XREVRANGE <chave> + - COUNT n` (mais novas primeiro). `chave` segue `^lab-server\.[a-z0-9._]{1,80}$`.

```jsonc
[ { "id": "1797268301230-0", "instante": "2026-12-14T13:11:41.230-04:00",
    "chave": "{\"id\":7}", "valor": "{\"before\":null,\"after\":{...},\"source\":{...},\"op\":\"u\",...}",
    "op": "u", "bytes": 512, "campos": ["key", "value", "__DEBEZIUM.CONTEXT.CONNECTORNAME", "..."] } ]
```

### `POST /v1/server/comparar` `{ "produtoId": 7 }` → `Resultado<ComparacaoServer>`

`UPDATE` no produto e espera até 15 s o evento no Kafka (`lab.loja.produtos`) e no Valkey (`lab-server.loja.produtos`).

```jsonc
{ "produtoId": 7, "kafka": { /* EventoCdc */ }, "valkey": { /* EntradaStream */ }, "bytesKafka": 2140, "bytesValkey": 512 }
```

---

## Falhas e recuperação — `/v1/falhas` (módulo 10)

### `GET /v1/falhas` → `Resultado<EstadoFalhas>`

Slots com WAL retido, status dos conectores (ou Connect fora do ar), `heartbeat.interval.ms` e
`SHOW max_slot_wal_keep_size`. A tela consulta a cada 3 s durante o roteiro.

```jsonc
{ "lsnAtual": "0/1C2B000", "slots": [ /* Slot[] */ ], "connectDisponivel": false, "conectores": [],
  "heartbeatMs": 10000, "maxSlotWalKeepSize": "-1", "amostradoEm": "2026-12-14T13:50:02-04:00" }
```

### `GET /v1/falhas/conferencia?topico=lab.loja.produtos&lsnInicial=29533168&lsnFinal=29536256` → `Resultado<Conferencia>`

Lê o tópico inteiro e conta os eventos com `source.lsn` no intervalo, separando as repetições (mesma chave e LSN).

```jsonc
{ "topico": "lab.loja.produtos", "lsnInicial": 29533168, "lsnFinal": 29536256,
  "eventosNoIntervalo": 23, "unicos": 20, "duplicados": 3,
  "exemplos": [ { "chave": "{\"id\":7}", "lsn": 29533400, "vezes": 2 } ] }
```

---

## Console — `/v1/console` (módulo 11)

### `GET /v1/console/bloqueios` → `Resultado<Bloqueio[]>`

```jsonc
[ { "alvo": "POSTGRES", "regra": "ALTER SYSTEM", "motivo": "Muda o postgresql.auto.conf e sobrevive a restarts ...",
    "alternativa": "Edite postgres/postgresql.conf e rode docker compose restart postgres" } ]
```

### `POST /v1/console/connect` `{ "metodo": "GET", "caminho": "/connectors/lab-loja/topics", "corpo": null }` → `Resultado<RespostaConnect>`

Requisição livre à API do Connect. Bloqueia `DELETE` de conectores fora do prefixo `lab-` (403).

```jsonc
{ "status": 200, "corpo": "{\"lab-loja\":{\"topics\":[\"lab.loja.clientes\"]}}", "json": true }
```

### `POST /v1/console/sql` `{ "sql": "SELECT * FROM pg_stat_replication" }` → `Resultado<RespostaSql>`

SQL livre como `lab_admin` no banco `loja` (até 200 linhas). Bloqueia `DROP DATABASE`, `ALTER SYSTEM`,
`pg_drop_replication_slot` de slots fora do prefixo `lab_` (e de `lab_server`), `DROP ROLE`,
`pg_terminate_backend` e `COPY ... PROGRAM` (403).

```jsonc
{ "tabela": { /* Tabela */ } }
```
