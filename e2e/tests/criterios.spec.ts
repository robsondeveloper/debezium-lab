// Critérios de aceite específicos do debezium-lab (labs-spec/09-debezium-lab.md, seção 10), um por teste, mais o
// preparar idempotente, a CLI do terminal e o bloqueio do console. O teste de falha para e religa o Connect com
// `docker compose` (o backend não controla containers): rode com o lab no ar, a partir de e2e/.
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import type { APIRequestContext, Page } from '@playwright/test';
import { clicar, expect, semViolacoes, test } from './apoio';

const RAIZ = resolve(import.meta.dirname, '../..');

function compose(...args: string[]): string {
  return execFileSync('docker', ['compose', ...args], { cwd: RAIZ, encoding: 'utf8', timeout: 240_000 });
}

function docker(...args: string[]): string {
  return execFileSync('docker', args, { encoding: 'utf8', timeout: 60_000 });
}

interface SlotApi {
  nome: string;
  ativo: boolean;
  walRetidoBytes: number;
}

async function dados<T>(request: APIRequestContext, caminho: string): Promise<T> {
  const resposta = await request.get(caminho);
  expect(resposta.ok(), `GET ${caminho}`).toBe(true);
  return ((await resposta.json()) as { dados: T }).dados;
}

async function estadoLab(request: APIRequestContext): Promise<string> {
  const saude = await request.get('/v1/sistema/saude').catch(() => null);
  return saude?.ok() ? ((await saude.json()) as { dados: { estado: string } }).dados.estado : 'sem resposta';
}

/** Espera o lab ATIVO (Postgres, Connect com os 3 conectores RUNNING, Debezium Server e Valkey). */
async function aguardarLabAtivo(request: APIRequestContext): Promise<void> {
  await expect.poll(() => estadoLab(request), { timeout: 180_000, intervals: [2_000] }).toBe('ATIVO');
}

/** As CLIs que o terminal mostra (o botão "copiar" de cada chamada tem a CLI no nome acessível). */
async function clis(page: Page): Promise<string[]> {
  const rotulos = await page
    .locator('app-terminal-dock button.copiar')
    .evaluateAll((botoes) => botoes.map((b) => b.getAttribute('aria-label') ?? ''));
  return rotulos.map((r) => r.replace(/^Copiar a CLI: /, ''));
}

test.beforeEach(async ({ request }) => {
  await aguardarLabAtivo(request);
});

test('Preparar dados é idempotente: na segunda vez, os 9 passos já existiam', async ({ page }) => {
  await page.goto('/');
  await clicar(page, 'Preparar dados');
  await expect(page.locator('.passos-preparacao')).toContainText('Preparar dados: 9 passos');
  await expect(page.locator('.passos-preparacao')).toContainText('0 criados, 0 atualizados, 9 já existiam');
  await expect(page.locator('main')).toContainText('lab-loja');
  await semViolacoes(page);
});

test('um INSERT pela tela gera o evento op=c visível em até 2 s', async ({ page }) => {
  await page.goto('/eventos');
  await expect(page.locator('main')).toContainText('SSE: conectado');
  const email = `e2e-${Date.now().toString(16)}@exemplo.com.br`;
  await page.getByLabel('E-mail').fill(email);
  const resposta = page.waitForResponse((r) => r.url().endsWith('/v1/eventos/clientes') && r.request().method() === 'POST');
  await clicar(page, 'INSERT em clientes');
  await resposta;
  const evento = page.locator('app-evento-cdc', { hasText: email }).first();
  await expect(evento).toBeVisible({ timeout: 2_000 });
  await expect(evento).toContainText('c · create');
  await semViolacoes(page);
});

test('REPLICA IDENTITY DEFAULT × FULL: o before vem nulo em produtos e completo em clientes', async ({ page }) => {
  await page.goto('/eventos');
  await expect(page.locator('main')).toContainText('SSE: conectado');
  await expect(page.locator('.identidade')).toContainText('loja.produtos');
  // produtos está em DEFAULT (o preparar garante): o before do UPDATE vem nulo
  await clicar(page, 'Estoque + 1 no produto 2');
  const deProduto = page.locator('app-evento-cdc', { hasText: 'lab.loja.produtos' }).first();
  await expect(deProduto).toContainText('u · update');
  await expect(deProduto).toContainText('before nulo');
  // clientes está em FULL: o before vem com a linha inteira e a cidade aparece como mudada
  await page.getByRole('button', { name: /^UPDATE na cidade do cliente / }).first().click();
  const deCliente = page.locator('app-evento-cdc', { hasText: 'lab.loja.clientes' }).first();
  await expect(deCliente).toContainText('u · update');
  await expect(deCliente.locator('tr.mudou', { hasText: 'cidade' })).toBeVisible();
  await expect(deCliente).not.toContainText('before nulo');
  await semViolacoes(page);
});

test('dual write com falha perde o evento; outbox com a mesma falha não perde; rollback não gera evento', async ({
  page,
}) => {
  await page.goto('/outbox');
  const marcarFalha = page.getByLabel('Cair antes de publicar (depois do COMMIT)');
  const resultados = page.locator('.resultado');

  await clicar(page, 'Dual write');
  await marcarFalha.check();
  await clicar(page, 'Criar pedido');
  await expect(resultados.first()).toContainText('evento PERDIDO');
  const pedidoPerdido = (await resultados.first().textContent())!.match(/pedido\s+(\d+)/)![1];

  await clicar(page, 'Outbox');
  await clicar(page, 'Criar pedido');
  await expect(resultados.first()).toContainText('evento via CDC');
  const pedidoOutbox = (await resultados.first().textContent())!.match(/pedido\s+(\d+)/)![1];
  // o evento do outbox chega pelo conector lab-outbox, com o header tipoEvento
  await expect(page.locator('app-evento-cdc', { hasText: 'tipoEvento=PedidoCriado' }).first()).toBeVisible();

  await marcarFalha.uncheck();
  await page.getByLabel('ROLLBACK em vez de COMMIT (só outbox)').check();
  await clicar(page, 'Criar pedido');
  await expect(resultados.first()).toContainText('nada (rollback)');
  await expect(resultados.first()).toContainText('não ficou no banco');

  // A conciliação: o pedido do dual write está entre os sem evento; o do outbox não
  await expect
    .poll(
      async () => {
        await clicar(page, 'Atualizar');
        return page.locator('.aviso-msg').textContent();
      },
      { timeout: 30_000, intervals: [2_000] },
    )
    .toContain(pedidoPerdido);
  await expect(page.locator('.aviso-msg')).not.toContainText(new RegExp(`\\b${pedidoOutbox}\\b`));
  await semViolacoes(page);
});

test('docker compose stop/start connect: nenhum evento se perde e a tela mostra o WAL retido', async ({
  page,
  request,
}) => {
  await page.goto('/falhas');
  await expect(page.locator('main')).toContainText('no ar');
  const slotLoja = page.locator('app-tabela-slots tr', { hasText: 'lab_loja' }).first();
  try {
    compose('stop', 'connect');
    await expect(page.locator('main')).toContainText('fora do ar', { timeout: 30_000 });
    await expect(slotLoja).toContainText('inativo');
    const antes = (await dados<{ slots: SlotApi[] }>(request, '/v1/falhas')).slots.find((s) => s.nome === 'lab_loja')!;

    await clicar(page, 'Gerar 50 mudanças');
    await expect(page.locator('main')).toContainText('1 lote(s), 50 UPDATEs');
    // O WAL retido pelo slot parado cresce, e a tabela da tela mostra o valor
    await expect
      .poll(async () => (await dados<{ slots: SlotApi[] }>(request, '/v1/falhas')).slots.find((s) => s.nome === 'lab_loja')!.walRetidoBytes)
      .toBeGreaterThan(antes.walRetidoBytes);
    const retidoNaTela = (await slotLoja.locator('td.num').textContent())!.trim();
    expect(retidoNaTela).toMatch(/\d/);
  } finally {
    compose('start', 'connect');
  }
  await aguardarLabAtivo(request);
  await expect(slotLoja).toContainText('ativo');

  // Todos os 50 UPDATEs chegaram ao tópico (talvez algum repetido: at-least-once)
  await expect
    .poll(
      async () => {
        await clicar(page, 'Conferir o tópico');
        return page.locator('main').textContent();
      },
      { timeout: 120_000, intervals: [3_000] },
    )
    .toContain('50 de 50');
  await semViolacoes(page);
});

test('o Debezium Server grava no Valkey, e valkey-cli XRANGE no container mostra o evento', async ({ page }) => {
  await page.goto('/server');
  await expect(page.locator('main')).toContainText('UP');
  await page.getByLabel('id do produto').fill('9');
  const resposta = page.waitForResponse((r) => r.url().endsWith('/v1/server/comparar'), { timeout: 60_000 });
  await clicar(page, 'UPDATE e comparar');
  const corpo = (await (await resposta).json()) as { dados: { kafka: unknown; valkey: unknown } };
  expect(corpo.dados.kafka, 'evento no Kafka').not.toBeNull();
  expect(corpo.dados.valkey, 'entrada no Valkey').not.toBeNull();
  await expect(page.locator('main')).toContainText('Valkey · lab-server.loja.produtos');
  const idEntrada = (await page.locator('p', { hasText: /^\s*id \d+-\d+/ }).first().textContent())!.match(/(\d+-\d+)/)![1];

  const saida = docker('exec', 'debezium-lab-valkey', 'valkey-cli', 'XRANGE', 'lab-server.loja.produtos', idEntrada, idEntrada);
  expect(saida).toContain(idEntrada);
  expect(saida).toContain('"id":9');
  expect(saida).toContain('"op":"u"');
  await semViolacoes(page);
});

test('a CLI do terminal roda no container e devolve os slots que a tela mostra', async ({ page }) => {
  await page.goto('/');
  await expect(page.locator('main')).toContainText('lab_server');
  let cli: string | undefined;
  await expect
    .poll(async () => (cli = (await clis(page)).find((c) => c.includes('pg_replication_slots'))))
    .toBeTruthy();
  expect(cli).toMatch(/^docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "/);
  const saida = execFileSync('sh', ['-c', cli!.replace('docker exec -it ', 'docker exec -i ')], {
    encoding: 'utf8',
    timeout: 60_000,
  });
  for (const slot of ['lab_loja', 'lab_outbox', 'lab_transformado', 'lab_server']) expect(saida).toContain(slot);
});

test('o console bloqueia ALTER SYSTEM com 403 e explica a alternativa', async ({ page }) => {
  await page.goto('/console');
  await clicar(page, 'ALTER SYSTEM (bloqueado)');
  await clicar(page, 'Executar');
  await expect(page.locator('.erro-msg')).toContainText('ALTER SYSTEM');
  await expect(page.locator('main')).toContainText('Edite postgres/postgresql.conf');
  await semViolacoes(page);
});

test('o slot espião é descartável pela tela e removido pelo Recriar', async ({ page, request }) => {
  await page.goto('/wal');
  await clicar(page, 'Criar slot espião');
  await expect(page.locator('app-tabela-slots')).toContainText('lab_espiar');
  await clicar(page, 'UPDATE num produto');
  await clicar(page, 'Espiar (peek)');
  await expect(page.locator('.linhas-wal')).toContainText('table loja.produtos: UPDATE');
  await semViolacoes(page);
  await clicar(page, 'Descartar slot');
  await expect(page.locator('.ok-msg')).toContainText('Slot lab_espiar descartado');
  await expect(page.locator('app-tabela-slots')).not.toContainText('lab_espiar');

  // De novo, e agora quem remove é o Recriar do zero
  await clicar(page, 'Criar slot espião');
  await expect(page.locator('app-tabela-slots')).toContainText('lab_espiar');
  await page.goto('/');
  await clicar(page, 'Recriar do zero');
  await clicar(page, 'Confirmar: apagar conectores, offsets, slots e tópicos do lab e recriar');
  await expect(page.locator('.passos-preparacao')).toContainText('Recriar do zero', { timeout: 120_000 });
  const wal = await dados<{ espiaoExiste: boolean; slots: SlotApi[] }>(request, '/v1/wal');
  expect(wal.espiaoExiste).toBe(false);
  expect(wal.slots.map((s) => s.nome)).not.toContain('lab_espiar');
  expect(wal.slots.map((s) => s.nome)).toContain('lab_server');
  await aguardarLabAtivo(request);
  await semViolacoes(page);
});
