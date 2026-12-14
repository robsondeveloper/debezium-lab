# Debezium Lab

Laboratório didático para aprender **Change Data Capture (CDC)** na prática com o **[Debezium](https://debezium.io/)**:
a loja virtual grava clientes, produtos e pedidos num Postgres comum, e cada mudança sai do **WAL** como um
evento, para o **Kafka** (pelo Kafka Connect) e para **Valkey Streams** (pelo Debezium Server). Cada tela
exercita um recurso e **mostra o que aconteceu por baixo**: cada SQL no Postgres (com o `psql` equivalente),
cada chamada à API REST do Kafka Connect (com o `curl`), cada leitura de tópico (com o
`kafka-console-consumer.sh`), cada comando no Valkey (com o `valkey-cli`) e cada evento entregue ao navegador
por SSE, com o tempo que levou.

| Camada | Tecnologia |
|---|---|
| Banco de origem | Postgres 18.7 (`postgres:18.7-alpine`), `wal_level=logical`, plugin `pgoutput` (e `test_decoding` no módulo 2) |
| CDC com Kafka | Debezium 3.7.1.Final no Kafka Connect (`quay.io/debezium/connect:3.7.1.Final`, worker Kafka 4.3.1) |
| Broker | Apache Kafka 4.4.0 (`apache/kafka:4.4.0`), 1 nó KRaft (broker + controller) |
| CDC sem Kafka | Debezium Server 3.7.1.Final (`quay.io/debezium/server:3.7.1.Final`), sink Redis apontando para o Valkey |
| Streams | Valkey 9.2.2 (`valkey/valkey:9.2.2-alpine`) |
| Backend | Java 25 + Quarkus 4.0.2 + JDBC (Agroal) + `kafka-clients` 4.4.0 + cliente Redis do Quarkus |
| Frontend | Angular 22 (standalone, signals, zoneless) servido por nginx, eventos de CDC ao vivo por SSE |
| Infra | Docker Compose |

## O que é o Debezium?

O Debezium é uma plataforma de **CDC baseada em log**: em vez de consultar as tabelas de tempos em tempos, ele
lê o **log de transações** do banco (o WAL no Postgres, o binlog no MySQL, o redo log no Oracle) e transforma
cada `INSERT`, `UPDATE` e `DELETE` commitado num evento, em ordem, com a linha antes e depois da mudança. Nasceu
na Red Hat em 2016 (Randall Hauch e Gunnar Morling), tem licença **Apache 2.0** e, desde 2025, é um projeto da
**Commonhaus Foundation**. Roda de três formas: como conectores do **Kafka Connect** (a mais comum), como o
**Debezium Server** (uma aplicação Quarkus sozinha, com sinks para Kafka, Redis/Valkey, NATS, Pulsar, Kinesis…)
e como **Debezium Engine**, embutido numa aplicação Java.

Ideias centrais que o laboratório explora:

- **WAL + decodificação lógica + slot** → o Postgres escreve tudo no WAL; com `wal_level=logical`, um slot de
  replicação lógica entrega as mudanças decodificadas e guarda até onde o consumidor confirmou. Enquanto o slot
  existir, o WAL não confirmado não é apagado.
- **Um slot por consumidor** → o Connect e o Debezium Server leem o mesmo banco por slots diferentes
  (`lab_loja` e `lab_server`), cada um no seu ritmo.
- **O envelope** → `before`, `after`, `source` (LSN, transação, tabela) e `op` (`c`, `u`, `d`, `r`). O
  `before` depende da `REPLICA IDENTITY` da tabela; o delete é seguido de um tombstone.
- **Snapshot** → a primeira subida emite a tabela inteira (`op=r`); o snapshot incremental relê uma tabela em
  janelas, com o conector rodando, a pedido de um sinal.
- **SMTs** → transformações por registro no caminho para o Kafka: tirar o envelope, renomear tópicos, filtrar
  tombstones, mascarar colunas.
- **Outbox** → gravar o evento numa tabela na mesma transação do negócio e deixar o CDC publicar resolve a
  perda de eventos do *dual write*.
- **At-least-once** → depois de uma queda, nada se perde, mas eventos podem chegar duas vezes; o consumidor
  deduplica pela chave e pelo LSN.

## Estrutura

```
debezium-lab/
├── backend/                       # Quarkus 4 (Java 25) + JDBC + kafka-clients + cliente Redis
├── frontend/                      # Angular 22
├── e2e/                           # Playwright: critérios de aceite e acessibilidade no navegador
├── postgres/
│   ├── postgresql.conf            # wal_level=logical, slots, wal senders (comentado linha a linha)
│   ├── pg_hba.conf                # quem pode conectar e replicar
│   └── init.sql                   # schema loja, papel lab_cdc, publication do Debezium Server, dados iniciais
├── kafka/
│   └── server.properties          # 1 nó KRaft, listeners INTERNAL/EXTERNAL/CONTROLLER, RF 1 (comentado)
├── debezium-server/
│   └── application.properties     # fonte Postgres (slot lab_server) e sink Redis → Valkey (comentado)
├── docs/API.md                    # contrato da API REST do backend
└── docker-compose.yml
```

## Como rodar

Pré-requisito: Docker com Compose e ~2,5 GB de memória livre. Não é preciso ter Java, Maven, Node, Postgres
nem Kafka instalados: o build acontece dentro dos containers.

```bash
docker compose up -d --build
```

| Serviço | Endereço | Porta padrão evitada |
|---|---|---|
| Frontend (interface de estudo) | http://localhost:25200 | 80 / 4200 |
| Backend (API didática + Swagger) | http://localhost:29080/q/swagger-ui | 8080 |
| Postgres (banco `loja`) | `localhost:25436` (usuário `lab_admin`, senha `lab_admin_senha`) | 5432 |
| Kafka (bootstrap no host) | `localhost:29095` | 9092 |
| Kafka Connect (API REST) | http://localhost:28083 | 8083 |
| Valkey | `localhost:36379` | 6379 |
| Debezium Server | só na rede do compose (`debezium-server:8080`, health em `/q/health`) | 8080 |

Todas as portas são publicadas só em `127.0.0.1`. O listener INTERNAL do Kafka (19092) e o CONTROLLER (9093)
ficam só na rede interna do compose.

### O que acontece na primeira subida

1. O Postgres roda o `init.sql`: schema `loja` com `clientes`, `produtos`, `pedidos`, `itens_pedido`, `outbox` e
   `debezium_signal`, 20 clientes, 50 produtos, o papel `lab_cdc` (`REPLICATION` + `SELECT` só nas tabelas do
   lab) e a publication `lab_server_pub` do Debezium Server.
2. O Kafka formata o armazenamento (1 nó KRaft) e o Kafka Connect cria os tópicos internos
   `lab-connect-{configs,offsets,status}` com RF 1.
3. O Debezium Server cria o slot `lab_server`, faz o snapshot inicial de `clientes` e `produtos` e passa a gravar
   nos streams `lab-server.loja.clientes` e `lab-server.loja.produtos` do Valkey.
4. O backend espera o Postgres, o Connect, o Kafka e o Valkey e **prepara** o lab de forma **idempotente**
   (9 passos, com retentativa enquanto o Connect sobe): publications `lab_loja`, `lab_outbox` e
   `lab_transformado`, `REPLICA IDENTITY FULL` em `clientes` (e `DEFAULT` em `produtos`, para comparar) e os
   conectores `lab-loja`, `lab-outbox` e `lab-transformado`, que criam os slots e fazem o snapshot inicial. A
   tela inicial tem **Preparar dados** (de novo, tudo volta como "já existia") e **Recriar do zero**.

### CLI no container

Os comandos que aparecem no terminal do lab rodam nos containers:

```bash
docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "SELECT slot_name, active, confirmed_flush_lsn FROM pg_replication_slots"
docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "UPDATE loja.clientes SET cidade = 'Sinop' WHERE id = 3"
curl -s http://localhost:28083/connectors/lab-loja/status
docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 \
  --topic lab.loja.clientes --from-beginning --property print.key=true --max-messages 3
docker exec -it debezium-lab-valkey valkey-cli XRANGE lab-server.loja.produtos - + COUNT 3
docker exec -it debezium-lab-valkey valkey-cli HGETALL metadata:debezium:offsets
```

### Parar

```bash
docker compose down        # para e remove os containers; banco, tópicos e streams ficam nos volumes
docker compose down -v     # remove também os dados: a próxima subida recria o banco, os slots e os conectores
```

## Roteiro de estudo

| # | Módulo | Recurso | Cenário | Operações principais |
|---|---|---|---|---|
| 1 | Início e visão geral | pipeline completo | Os dois caminhos do CDC, os slots, as publications e os conectores | `GET /connectors?expand=status`, `pg_replication_slots`, `pg_publication_tables`, preparar/recriar |
| 2 | Decodificação lógica por baixo | slot `lab_espiar` (`test_decoding`) | Espiar e consumir o WAL à mão; ver o WAL retido crescer | `pg_create_logical_replication_slot`, `pg_logical_slot_peek_changes` × `get_changes`, `pg_wal_lsn_diff` |
| 3 | Conector Postgres | `lab-loja` | Config explicada; pausar, parar, retomar sem perder eventos | `pause`/`resume`/`stop`/`restart`, `GET`/`DELETE .../offsets` (KIP-875) |
| 4 | Eventos de mudança | `lab.loja.clientes`, `lab.loja.produtos` | c, u, d e tombstone ao vivo; `REPLICA IDENTITY DEFAULT` × `FULL` | DML por JDBC, `Fetch`, `ALTER TABLE ... REPLICA IDENTITY`, SSE |
| 5 | Snapshot | `loja.debezium_signal` | Snapshot incremental com UPDATEs no meio; conferir com o banco | `INSERT` do sinal `execute-snapshot`, leitura do tópico inteiro |
| 6 | Transformações (SMT) | `lab-transformado` | O mesmo UPDATE com e sem envelope; e-mail mascarado; schema no JSON | `ExtractNewRecordState`, `RegexRouter`, `Filter` + `RecordIsTombstone`, `column.mask.with` |
| 7 | Outbox | `loja.outbox` → `lab.outbox.pedido` | Dual write que cai × outbox que cai × rollback | transação com a outbox, `EventRouter`, `Produce` direto, conciliação |
| 8 | Mudanças de schema | `ALTER TABLE loja.clientes` | Coluna nova, removida e com tipo novo; procurar DDL no tópico | `ALTER TABLE`, `information_schema.columns` |
| 9 | Debezium Server → Valkey Streams | `lab-server.loja.*` | O mesmo UPDATE no Kafka e no Valkey | `XINFO STREAM`, `XREVRANGE`, `HGETALL metadata:debezium:offsets`, `/q/health` |
| 10 | Falhas e recuperação | `pg_replication_slots` | `docker compose stop connect`, 50 mudanças, `start`, conferir perda e duplicatas | WAL retido, `max_slot_wal_keep_size`, heartbeat, conferência por chave e LSN |
| 11 | Console | API do Connect e SQL | Chamadas e consultas livres | qualquer verbo e caminho do Connect; SQL como `lab_admin`; lista de bloqueio |

Objetos criados pelo lab:

| Objeto | Para quê |
|---|---|
| Schema `loja`: `clientes`, `produtos`, `pedidos`, `itens_pedido`, `outbox`, `debezium_signal` | Domínio, outbox e sinais |
| Papel `lab_cdc` (`REPLICATION` + `SELECT`, e escrita só em `debezium_signal`) | Usuário mínimo dos conectores |
| Publications `lab_loja` (4 tabelas do domínio + sinais), `lab_outbox` (só `outbox`), `lab_transformado` (só `clientes`) e `lab_server_pub` (do `init.sql`) | O que cada slot decodifica |
| Slots `lab_loja`, `lab_outbox`, `lab_transformado`, `lab_server` (e `lab_espiar`, temporário) | Um por consumidor |
| Conectores `lab-loja`, `lab-outbox`, `lab-transformado` | CDC, outbox e SMTs |
| Tópicos `lab.loja.*`, `lab.outbox.pedido`, `lab-transformado.*`, `lab-connect-{configs,offsets,status}` | Eventos e estado do Connect |
| Streams `lab-server.loja.clientes` e `lab-server.loja.produtos` e o hash `metadata:debezium:offsets` no Valkey | CDC sem Kafka |

A spec previa um conector e um slot para o Kafka Connect. O lab usa três (`lab-loja`, `lab-outbox`,
`lab-transformado`), cada um com slot e publication próprios: o outbox precisa só da tabela `outbox` com o
`EventRouter`, e o módulo 6 precisa das SMTs sem estragar os eventos crus do módulo 4.

### Sugestões para observar

- No terminal, a CLI de cada chamada: copie e cole. O `psql` gerado já vem com `docker exec`, e o `curl` do
  Connect com o método e o corpo.
- No módulo 2, `peek` duas vezes devolve as mesmas linhas; `get` avança o `confirmed_flush_lsn` e a próxima
  leitura vem vazia. Gere 20 mudanças e veja o WAL retido do `lab_espiar` passar dos outros slots.
- Pause o `lab-loja`, faça 3 INSERTs e retome: os eventos chegam juntos, sem perda. Pare (`stop`) e leia o
  offset: o LSN do Connect e o `confirmed_flush_lsn` do slot andam juntos.
- Em `produtos` (`REPLICA IDENTITY DEFAULT`), o `before` de um UPDATE vem nulo; troque para `FULL` e repita.
- No snapshot incremental, os eventos saem com `source.snapshot = "incremental"`, e os UPDATEs feitos no meio
  vencem a leitura da janela.
- O evento transformado tem cerca de um quarto do tamanho do envelope. Ligue `schemas.enable` e veja o
  tamanho multiplicar.
- O pedido do dual write que caiu nunca aparece no tópico; o do outbox aparece, com o header `tipoEvento`.
- `ALTER TABLE ... ADD COLUMN telefone`: nenhum evento; o campo só aparece no próximo INSERT.
- O mesmo UPDATE de produto tem o mesmo `source.lsn` no Kafka e no Valkey, por slots diferentes.
- `docker compose stop connect`: o slot `lab_loja` fica inativo e o WAL retido sobe; depois do `start`, cai de
  novo e a conferência mostra os 50 UPDATEs.

### Exercícios propostos

1. **JDBC sink**: suba um segundo Postgres e replique `clientes` com um conector JDBC sink do Debezium.
2. **Debezium Engine**: embuta o motor do Debezium no backend (sem Connect) e compare o controle de offsets.
3. **Sinais via Kafka**: dispare o snapshot incremental por um tópico de sinais em vez da tabela.
4. **MySQL/MariaDB (leitura)**: compare binlog × WAL e por que lá existem eventos de DDL e um schema history.
5. **Outbox → NATS**: troque o sink do Debezium Server para NATS JetStream (prévia do nats-lab).
6. **Proteção de disco**: ative `max_slot_wal_keep_size`, pare o Connect e provoque a invalidação do slot
   (`wal_status = lost`).

## Desenvolvimento local (sem Docker para as aplicações)

Suba só a infraestrutura e rode backend e frontend na máquina:

```bash
docker compose up -d postgres kafka connect valkey debezium-server
```

**Backend** (JDK 25):

```bash
cd backend
./mvnw quarkus:dev        # http://localhost:29080 — Postgres 25436, Connect 28083, Kafka 29095, Valkey 36379
```

O Kafka anuncia dois endereços (`advertised.listeners`): `kafka:19092` para a rede do compose e
`localhost:29095` para o host. O Debezium Server não publica porta: no host, a saúde aparece como
**degradada** (o resto funciona); dentro do compose, como **ativa**. A config que o backend envia ao Connect
usa `postgres:5432`, porque quem conecta no banco é o Connect, de dentro da rede.

**Testes** do backend (`@QuarkusTest`, sem mocks, contra o Postgres, o Connect, o Kafka e o Valkey reais; não
há Dev Services para o Connect). Inteiramente em container, na **rede do compose** (perfil `compose`), sem
Maven local:

```bash
docker compose up -d --build
docker run --rm --network debezium-lab_default -v "$PWD/backend:/src:ro" \
  maven:3.9-eclipse-temurin-25 \
  sh -c 'cp -r /src /work && cd /work && mvn -B test -Dquarkus.test.profile=compose'
```

No host, com a infraestrutura no ar, também roda: `cd backend && ./mvnw test` (o teste de saúde espera
"degradado" nesse caso).

O teste **destrutivo** (Connect parado) fica fora da execução padrão (`@Tag("destrutivo")`):

```bash
docker compose stop connect
docker run --rm --network debezium-lab_default -v "$PWD/backend:/src:ro" maven:3.9-eclipse-temurin-25 \
  sh -c 'cp -r /src /work && cd /work && mvn -B test -Dquarkus.test.profile=compose -Dgrupos.excluidos=nenhum -Dtest=ConnectParadoTest'
docker compose start connect
```

**Frontend** (Node 22.22+ ou 24.15+):

```bash
cd frontend
npm install
npm start                 # http://localhost:25201 — /v1 é encaminhado para localhost:29080
npm test                  # Vitest: lógica das telas, terminal e axe em todas as rotas
npm run format:check      # Prettier
```

### Testes do frontend

As respostas usadas nos testes (`src/app/testes/respostas-api.ts`) foram **gravadas do backend real** com o lab
no ar (`python3 scripts/gravar-respostas.py`) e são tipadas com `core/api/modelos.ts`: se um DTO mudar, o
arquivo deixa de compilar. O teste de acessibilidade abre cada rota com essas respostas, clica nos botões que
levam aos resultados e roda o axe-core (WCAG 2.0, 2.1 e 2.2 A/AA). O jsdom não calcula cores, então o contraste
fica para o `e2e/`; a paleta de `src/styles/_tokens.scss` ("sismógrafo": papel quente, tinta ameixa, marca
coral e uma cor por área) foi conferida por `scripts/contraste.py`: todas as cores de tipo têm contraste ≥ 4,5:1
sobre branco, sobre o fundo, sobre `--superficie-2` e sobre o próprio tom claro (até 18%).

### Testes de ponta a ponta (`e2e/`)

Playwright contra o compose no ar (http://localhost:25200), um teste por critério de aceite e o axe **com**
contraste em todas as telas:

```bash
cd e2e
npm install
npx playwright install chromium
npx playwright test
```

O teste de falha para e religa o Connect com `docker compose` (o backend não controla containers), e o do
Valkey roda `valkey-cli XRANGE` no container. Rode a partir de `e2e/`, com o lab no ar.

## Configuração do Debezium

**`postgres/postgresql.conf`** (montado em `/etc/postgresql/postgresql.conf`), cada chave comentada:

- `wal_level = logical`: o WAL passa a ter o suficiente para reconstruir as linhas. **Exige reinício**, por isso
  vem desde a primeira subida.
- `max_replication_slots = 10` e `max_wal_senders = 10`: quatro slots fixos, o espião e folga para exercícios.
- `wal_keep_size = 0` e `max_slot_wal_keep_size` no padrão (`-1`, sem limite): quem segura WAL são só os slots,
  e o módulo 10 mostra o efeito. O exercício 6 liga o limite.
- `max_wal_size = 256MB`: checkpoints frequentes, para o WAL reciclado aparecer no lab.
- `log_replication_commands = on`: cada `CREATE_REPLICATION_SLOT` e `START_REPLICATION` vai para o log
  (`docker compose logs postgres`).

**Config dos conectores** (enviada pelo backend com `PUT /connectors/<nome>/config`; o módulo 3 explica cada
campo):

- `plugin.name=pgoutput`, `slot.name`, `publication.name` e `publication.autocreate.mode=disabled`: a
  publication é criada pelo `lab_admin` no preparar.
- `decimal.handling.mode=string`: `numeric` vira `"39.90"` em vez de bytes em base64.
- `snapshot.mode=initial`, `signal.data.collection=loja.debezium_signal` e `heartbeat.interval.ms=10000`.
- `lab-outbox`: `EventRouter` com `route.by.field=aggregatetype`, chave `aggregateid`, payload expandido e o
  `type` no header `tipoEvento`; `tombstones.on.delete=false`.
- `lab-transformado`: `ExtractNewRecordState` (`add.fields=op,source.ts_ms`,
  `delete.tombstone.handling.mode=rewrite`), `Filter` com `RecordIsTombstone`, `RegexRouter` e, quando ligado,
  `column.mask.with.12.chars=loja.clientes.email`.

**`kafka/server.properties`**: 1 nó KRaft (`process.roles=broker,controller`), listeners `INTERNAL://:19092`,
`EXTERNAL://:29095` (porta igual dentro e fora) e `CONTROLLER://:9093`, RF 1 em tudo e
`auto.create.topics.enable=true` (o Connect cria os tópicos de CDC no primeiro evento).

**`debezium-server/application.properties`**: fonte Postgres com slot e publication próprios (`lab_server` /
`lab_server_pub`), `topic.prefix=lab-server`, offsets no próprio Valkey (`RedisOffsetBackingStore`, hash
`metadata:debezium:offsets`), sink `redis` com `message.format=extended` (campos `key`, `value` e os headers) e
JSON sem schema.

**`docker-compose.yml`**: Connect com as variáveis da imagem Debezium (`BOOTSTRAP_SERVERS`, `GROUP_ID`,
`*_STORAGE_TOPIC`, `OFFSET_FLUSH_INTERVAL_MS=10000`) e `CONNECT_*` para o resto (RF 1 nos tópicos internos);
heap explícito no Connect e no Debezium Server; Valkey com `appendonly`.

**Armadilhas desta versão (Debezium 3.7.1, Postgres 18.7, Kafka 4.4.0) que o lab encontrou e documenta:**

- **Apagar um conector não apaga os offsets** (KIP-875): um conector novo com o mesmo nome continua do offset
  antigo, e se o slot foi recriado o LSN não bate. O **Recriar** faz `PUT .../stop`, `DELETE .../offsets` e só
  então `DELETE /connectors/<nome>`. `DELETE .../offsets` com o conector rodando é recusado (o lab responde 409).
- **Rebalance logo depois de apagar ou criar conectores**: o worker responde `500 RebalanceNeededException` ou
  `409` ("rebalance is in progress", "stale configuration") por alguns instantes. O backend tenta de novo (até
  10 s, cada tentativa aparece no terminal); sem isso, o Recriar parava no meio e só o primeiro conector voltava.
- **Slot ativo não pode ser apagado**: depois de parar o conector, o Recriar espera o slot ficar inativo antes
  do `pg_drop_replication_slot`. Ele nunca toca no `lab_server` nem na `lab_server_pub`.
- **Um slot por consumidor** e **publication criada pelo admin**: com `publication.autocreate.mode=filtered`, o
  conector tentaria criar a publication com o `lab_cdc`, que não é dono das tabelas.
- **A tabela de sinais está na publication**: é assim que o conector vê o `INSERT` do sinal. Efeito colateral:
  existe o tópico `lab.loja.debezium_signal`.
- **Tópicos apagados voltam sozinhos** se um consumidor pedir metadados com `allow.auto.create.topics=true` (o
  padrão do cliente) e o broker tiver `auto.create.topics.enable=true`. O consumidor do backend desliga a
  opção, senão o Recriar deixaria tópicos vazios no lugar.
- **Debezium Server só na rede interna**: a imagem não precisa de porta no host; o backend fala com ele por
  `debezium-server:8080` e, no `quarkus:dev`, mostra a saúde como degradada.
- **Postgres 18**: o Debezium 3.7 testa o conector do Postgres 14 ao 18; não foi preciso voltar ao 17.
- **RF 1**: com um broker só, os tópicos internos do Connect precisam de RF 1 (`CONNECT_*_REPLICATION_FACTOR`;
  a imagem não tem variável própria para isso).
- **`CONNECT_OFFSET_FLUSH_INTERVAL_MS` é ignorada** na imagem do Debezium: o entrypoint a sobrescreve com
  `OFFSET_FLUSH_INTERVAL_MS` (padrão 60000). Use a variável da imagem. Com 60 s, o primeiro offset de um conector
  recém-criado demora um minuto para aparecer em `GET .../offsets`.
- **A VM do Docker pode travar**: se o Postgres ficar 60 s sem resposta dos clientes, ele encerra todos os
  walsenders (`terminating walsender process due to replication timeout`, `wal_sender_timeout`). Os conectores
  e o Debezium Server se reconectam sozinhos e retomam do offset, um bom exemplo do módulo 10.

## Observações de segurança

Este laboratório é **apenas para estudo**:

- Senhas fixas no compose e no `init.sql` (`lab_admin`, `lab_cdc`). A API do Connect devolve
  `database.password` em claro e não tem autenticação; as portas só escutam em `127.0.0.1`. O backend mascara
  senhas no terminal e no console. Em produção: um `ConfigProvider` com segredos externos (o OpenBao do
  openbao-lab), a API do Connect protegida e TLS no Kafka.
- O `lab_cdc` tem `REPLICATION` e `SELECT` só nas tabelas do lab. Em produção, restrinja a origem no
  `pg_hba.conf` e use TLS na conexão de replicação.
- Eventos de CDC carregam dados pessoais no `before` e no `after`: o módulo 6 mostra o mascaramento de colunas
  no próprio conector.
- O backend não acessa o Docker (sem `docker.sock`): parar e subir o Connect é com você, pelo terminal.
- O console bloqueia o que derrubaria o lab: `DROP DATABASE`, `ALTER SYSTEM`, `DROP ROLE`,
  `pg_terminate_backend`, `COPY ... PROGRAM`, `pg_drop_replication_slot` fora de `lab_*` (e do `lab_server`) e
  `DELETE` de conectores fora de `lab-*`.
