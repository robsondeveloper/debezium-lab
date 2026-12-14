-- ---------------------------------------------------------------------------
-- Debezium Lab: init.sql (roda UMA vez, com o volume vazio, como lab_admin no banco "loja")
--
-- Mudou este arquivo? docker compose down -v && docker compose up -d --build
--
-- O que NÃO está aqui de propósito: a publication lab_loja, a REPLICA IDENTITY das tabelas e os
-- conectores. Quem cria é o "Preparar dados" do backend, para cada SQL aparecer no terminal da tela.
-- ---------------------------------------------------------------------------

-- --- Domínio: uma loja ------------------------------------------------------
CREATE SCHEMA loja AUTHORIZATION lab_admin;

CREATE TABLE loja.clientes (
    id         serial PRIMARY KEY,
    nome       text        NOT NULL,
    email      text        NOT NULL UNIQUE,
    cidade     text        NOT NULL,
    criado_em  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE loja.produtos (
    id         serial PRIMARY KEY,
    sku        text          NOT NULL UNIQUE,
    nome       text          NOT NULL,
    -- numeric: o Debezium entrega como string com decimal.handling.mode=string (o padrão "precise" gera bytes em base64)
    preco      numeric(10,2) NOT NULL CHECK (preco >= 0),
    estoque    integer       NOT NULL DEFAULT 0
);

CREATE TABLE loja.pedidos (
    id          serial PRIMARY KEY,
    cliente_id  integer       NOT NULL REFERENCES loja.clientes (id),
    status      text          NOT NULL DEFAULT 'NOVO',
    total       numeric(12,2) NOT NULL DEFAULT 0,
    criado_em   timestamptz   NOT NULL DEFAULT now()
);

CREATE TABLE loja.itens_pedido (
    id              serial PRIMARY KEY,
    pedido_id       integer       NOT NULL REFERENCES loja.pedidos (id) ON DELETE CASCADE,
    produto_id      integer       NOT NULL REFERENCES loja.produtos (id),
    quantidade      integer       NOT NULL CHECK (quantidade > 0),
    preco_unitario  numeric(10,2) NOT NULL
);

-- --- Outbox (módulo 7) ------------------------------------------------------
-- Colunas com os nomes que o SMT io.debezium.transforms.outbox.EventRouter espera por padrão:
--   id (id do evento) · aggregatetype (roteia o tópico) · aggregateid (chave da mensagem)
--   type (tipo do evento, vai para um header) · payload (corpo do evento)
-- O INSERT aqui acontece NA MESMA TRANSAÇÃO do INSERT em loja.pedidos: ou os dois existem, ou nenhum.
CREATE TABLE loja.outbox (
    id             uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregatetype  varchar(255) NOT NULL,
    aggregateid    varchar(255) NOT NULL,
    type           varchar(255) NOT NULL,
    payload        jsonb        NOT NULL,
    criado_em      timestamptz  NOT NULL DEFAULT now()
);

-- --- Sinais do Debezium (módulo 5) -------------------------------------------
-- signal.data.collection=loja.debezium_signal: um INSERT aqui com type='execute-snapshot' pede um snapshot
-- incremental. O conector também escreve nesta tabela as marcas de abertura e fechamento de cada janela
-- do snapshot (watermarks), por isso o lab_cdc tem INSERT/DELETE nela e ela precisa estar na publication.
CREATE TABLE loja.debezium_signal (
    id    varchar(42) PRIMARY KEY,
    type  varchar(32) NOT NULL,
    data  varchar(2048)
);

-- --- Papel mínimo do CDC ----------------------------------------------------
-- REPLICATION: pode abrir conexão de replicação, criar slots e ler o WAL decodificado.
-- SELECT: o snapshot (op=r) lê as tabelas com SELECT normal. Não é dono das tabelas nem superusuário.
-- Senha fixa de estudo (ver "Observações de segurança" no README).
CREATE ROLE lab_cdc WITH LOGIN REPLICATION PASSWORD 'lab_cdc_senha';
GRANT CONNECT ON DATABASE loja TO lab_cdc;
GRANT USAGE ON SCHEMA loja TO lab_cdc;
GRANT SELECT ON loja.clientes, loja.produtos, loja.pedidos, loja.itens_pedido, loja.outbox, loja.debezium_signal TO lab_cdc;
GRANT INSERT, UPDATE, DELETE ON loja.debezium_signal TO lab_cdc;
-- Tabelas criadas depois (exercícios) já nascem legíveis pelo CDC
ALTER DEFAULT PRIVILEGES FOR ROLE lab_admin IN SCHEMA loja GRANT SELECT ON TABLES TO lab_cdc;

-- --- Publication do Debezium Server ------------------------------------------
-- O Debezium Server sobe junto com o Postgres (antes do backend), então a publication dele nasce aqui.
-- Ele usa slot e publication PRÓPRIOS (lab_server / lab_server_pub): um slot tem uma única posição, e o
-- Connect e o Server brigariam por ela se dividissem o mesmo.
CREATE PUBLICATION lab_server_pub FOR TABLE loja.clientes, loja.produtos;

-- --- Dados iniciais: 20 clientes e 50 produtos ---------------------------------
INSERT INTO loja.clientes (nome, email, cidade) VALUES
    ('Ana Souza',         'ana.souza@exemplo.com.br',         'Cuiabá'),
    ('Bruno Lima',        'bruno.lima@exemplo.com.br',        'Várzea Grande'),
    ('Carla Mendes',      'carla.mendes@exemplo.com.br',      'Rondonópolis'),
    ('Diego Rocha',       'diego.rocha@exemplo.com.br',       'Sinop'),
    ('Elisa Prado',       'elisa.prado@exemplo.com.br',       'Tangará da Serra'),
    ('Fábio Nunes',       'fabio.nunes@exemplo.com.br',       'Cáceres'),
    ('Gabriela Costa',    'gabriela.costa@exemplo.com.br',    'Sorriso'),
    ('Henrique Alves',    'henrique.alves@exemplo.com.br',    'Lucas do Rio Verde'),
    ('Isabela Martins',   'isabela.martins@exemplo.com.br',   'Primavera do Leste'),
    ('João Pereira',      'joao.pereira@exemplo.com.br',      'Barra do Garças'),
    ('Karina Ribeiro',    'karina.ribeiro@exemplo.com.br',    'Alta Floresta'),
    ('Lucas Ferreira',    'lucas.ferreira@exemplo.com.br',    'Cuiabá'),
    ('Marina Gomes',      'marina.gomes@exemplo.com.br',      'Campo Grande'),
    ('Nicolas Barbosa',   'nicolas.barbosa@exemplo.com.br',   'Goiânia'),
    ('Olívia Cardoso',    'olivia.cardoso@exemplo.com.br',    'Porto Velho'),
    ('Paulo Teixeira',    'paulo.teixeira@exemplo.com.br',    'Brasília'),
    ('Quésia Moreira',    'quesia.moreira@exemplo.com.br',    'São Paulo'),
    ('Rafael Dias',       'rafael.dias@exemplo.com.br',       'Curitiba'),
    ('Sabrina Castro',    'sabrina.castro@exemplo.com.br',    'Belo Horizonte'),
    ('Tiago Araújo',      'tiago.araujo@exemplo.com.br',      'Salvador');

-- 10 produtos-base × 5 variações = 50 produtos, com preço e estoque determinísticos
INSERT INTO loja.produtos (sku, nome, preco, estoque)
SELECT format('SKU-%s-%s', upper(b.codigo), v.n),
       b.nome || ' ' || v.variacao,
       round((b.preco * v.fator)::numeric, 2),
       10 + ((b.ordem * 7 + v.n * 13) % 90)
FROM (VALUES (1, 'cafe',     'Café especial',        39.90),
             (2, 'caneca',   'Caneca de cerâmica',   49.90),
             (3, 'mochila',  'Mochila urbana',      229.00),
             (4, 'teclado',  'Teclado mecânico',    489.00),
             (5, 'mouse',    'Mouse sem fio',       159.90),
             (6, 'fone',     'Fone de ouvido',      349.00),
             (7, 'garrafa',  'Garrafa térmica',      89.90),
             (8, 'caderno',  'Caderno pontilhado',   34.50),
             (9, 'luminaria','Luminária de mesa',   199.00),
             (10,'cadeira',  'Cadeira ergonômica', 1290.00)) AS b(ordem, codigo, nome, preco)
CROSS JOIN (VALUES (1, 'P',       0.90),
                   (2, 'M',       1.00),
                   (3, 'G',       1.15),
                   (4, 'Preto',   1.05),
                   (5, 'Edição limitada', 1.40)) AS v(n, variacao, fator)
ORDER BY b.ordem, v.n;
