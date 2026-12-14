// Lógica pura das telas (parsers, formatadores e montagem de pedidos), com as respostas gravadas do backend real.
import {
  classeEstadoConector,
  classeOp,
  diffEvento,
  distanciaLsn,
  lsnParaNumero,
  textoChave,
} from './core/util/cdc';
import { acoesPermitidas } from './features/conector/conector-page/conector-page';
import {
  celula,
  corpoResposta,
  montarPedidoConnect,
  validarConnect,
} from './features/console/console-page/console-page';
import {
  emailExemplo,
  filtrarEventos,
  validarCliente,
} from './features/eventos/eventos-page/eventos-page';
import { intervaloLotes, walRetidoPrincipal } from './features/falhas/falhas-page/falhas-page';
import {
  classeEstado,
  modulosPorGrupo,
  resumirPassos,
  totalEventos,
} from './features/inicio/inicio-page/inicio-page';
import { classeDestino } from './features/outbox/outbox-page/outbox-page';
import { acoesSchema } from './features/schema/schema-page/schema-page';
import { valorEntrada } from './features/server/server-page/server-page';
import { resumirOps } from './features/snapshot/snapshot-page/snapshot-page';
import { reducaoPercentual } from './features/transformacoes/transformacoes-page/transformacoes-page';
import { tipoLinhaWal } from './features/wal/wal-page/wal-page';
import { MODULOS } from './core/modulos';
import {
  getFalhas,
  getRecentesClientes,
  getServerStream,
  getSistemaStatus,
  postConsoleConnect,
  postLote,
  postSistemaPreparar,
  postTransformacoesComparar,
  postWalEspiar,
} from './testes/respostas-api';

describe('LSN e eventos (core/util/cdc)', () => {
  it('converte o LSN alto/baixo em hexadecimal para número', () => {
    expect(lsnParaNumero('0/1C2A3F0')).toBe(0x1c2a3f0);
    expect(lsnParaNumero('1/0')).toBe(2 ** 32);
    expect(lsnParaNumero('lixo')).toBeNull();
    expect(lsnParaNumero(null)).toBeNull();
  });

  it('o lote gravado tem o número do LSN coerente com o texto', () => {
    expect(lsnParaNumero(postLote.lsnInicial)).toBe(postLote.lsnInicialNumero);
    expect(lsnParaNumero(postLote.lsnFinal)).toBe(postLote.lsnFinalNumero);
    expect(distanciaLsn(postLote.lsnInicial, postLote.lsnFinal)).toBeGreaterThan(0);
  });

  it('marca os campos que mudaram entre before e after num update real', () => {
    const original = postTransformacoesComparar.original!;
    expect(original.op).toBe('u');
    const linhas = diffEvento(original);
    expect(linhas.find((l) => l.campo === 'cidade')?.mudou).toBe(true);
    expect(linhas.find((l) => l.campo === 'id')?.mudou).toBe(false);
  });

  it('num insert nada é marcado como mudança e o before aparece como —', () => {
    const linhas = diffEvento({ before: null, after: { id: 1, nome: 'A' } });
    expect(linhas.every((l) => !l.mudou && l.antes === '—')).toBe(true);
  });

  it('escreve a chave e escolhe as classes dos badges', () => {
    expect(textoChave({ id: 7 })).toBe('id=7');
    expect(textoChave(null)).toBe('(sem chave)');
    expect(classeOp('c')).toContain('badge--ok');
    expect(classeOp('d')).toContain('badge--perigo');
    expect(classeOp('r')).toContain('badge--alerta');
    expect(classeEstadoConector('RUNNING')).toContain('badge--ok');
    expect(classeEstadoConector('FAILED')).toContain('badge--perigo');
    expect(classeEstadoConector('STOPPED')).toContain('badge--alerta');
  });
});

describe('Início', () => {
  it('resume os passos da preparação gravada', () => {
    const r = resumirPassos(postSistemaPreparar);
    expect(r.CRIADO + r.ATUALIZADO + r.JA_EXISTIA).toBe(postSistemaPreparar.passos.length);
  });

  it('soma os eventos dos tópicos de CDC', () => {
    expect(totalEventos(getSistemaStatus)).toBe(
      getSistemaStatus.topicos.reduce((s, t) => s + t.mensagens, 0),
    );
    expect(classeEstado('DEGRADADO')).toContain('badge--alerta');
  });

  it('agrupa os 10 módulos (sem o início) nos grupos', () => {
    const grupos = modulosPorGrupo(MODULOS.filter((m) => m.rota !== ''));
    // Fundamentos só tem o início, então fica de fora
    expect(grupos.map((g) => g.grupo)).toEqual(['CDC', 'Padrões', 'Operação', 'Ferramentas']);
    expect(grupos.flatMap((g) => g.modulos)).toHaveLength(10);
  });
});

describe('WAL', () => {
  it('classifica as linhas do test_decoding', () => {
    const tipos = postWalEspiar.mudancas.map((m) => tipoLinhaWal(m.dados));
    expect(tipos).toContain('begin');
    expect(tipos).toContain('commit');
    expect(tipos).toContain('mudanca');
    expect(tipoLinhaWal('table loja.produtos: UPDATE: id[integer]:7')).toBe('mudanca');
  });
});

describe('Conector', () => {
  it('só permite as ações que fazem sentido no estado', () => {
    expect([...acoesPermitidas('RUNNING')]).toEqual(['pausar', 'parar']);
    expect([...acoesPermitidas('PAUSED')]).toEqual(['retomar', 'parar']);
    expect([...acoesPermitidas('STOPPED')]).toEqual(['retomar']);
  });
});

describe('Eventos', () => {
  it('valida o formulário de cliente', () => {
    expect(
      validarCliente({ nome: 'A', email: emailExemplo('abc123'), cidade: 'Cuiabá' }),
    ).toBeNull();
    expect(validarCliente({ nome: '', email: 'a@b.com', cidade: 'X' })).toContain('nome');
    expect(validarCliente({ nome: 'A', email: 'sem-arroba', cidade: 'X' })).toContain('e-mail');
    expect(validarCliente({ nome: 'A', email: 'a@b.com', cidade: ' ' })).toContain('cidade');
  });

  it('filtra por tópico e mostra do mais novo para o mais antigo', () => {
    const lista = filtrarEventos(getRecentesClientes, 'clientes');
    expect(lista).toHaveLength(getRecentesClientes.length);
    expect(lista[0].offset).toBeGreaterThan(lista[lista.length - 1].offset);
    expect(filtrarEventos(getRecentesClientes, 'produtos')).toEqual([]);
  });
});

describe('Snapshot, SMT, outbox e schema', () => {
  it('resume as ops na ordem c, u, d, r', () => {
    expect(resumirOps({ r: 50, u: 10 })).toBe('u: 10 · r: 50');
    expect(resumirOps({})).toBe('nenhum evento');
  });

  it('calcula a redução do evento transformado', () => {
    const c = postTransformacoesComparar;
    expect(reducaoPercentual(c.bytesOriginal, c.bytesTransformado)).toBeGreaterThan(30);
    expect(reducaoPercentual(0, 10)).toBe(0);
  });

  it('destaca o evento perdido do dual write', () => {
    expect(classeDestino('PERDIDO')).toContain('badge--perigo');
    expect(classeDestino('VIA_CDC')).toContain('badge--ok');
  });

  it('oferece só os ALTER TABLE possíveis', () => {
    expect(acoesSchema(false)).toEqual(['ADICIONAR_TELEFONE']);
    expect(acoesSchema(true)).toEqual(['ALTERAR_TIPO_TELEFONE', 'REMOVER_TELEFONE']);
  });
});

describe('Server, falhas e console', () => {
  it('lê o value de uma entrada de stream como JSON', () => {
    const valor = valorEntrada(getServerStream[0]) as Record<string, unknown>;
    expect(valor).toHaveProperty('op');
    expect(valorEntrada({ valor: 'texto' })).toBe('texto');
    expect(valorEntrada({ valor: null })).toBeNull();
  });

  it('acha o WAL retido do lab_loja e junta os lotes num intervalo', () => {
    expect(walRetidoPrincipal(getFalhas)).toBeGreaterThanOrEqual(0);
    expect(walRetidoPrincipal(null)).toBe(0);
    const i = intervaloLotes([postLote, { ...postLote, lsnInicialNumero: 1, lsnFinalNumero: 2 }]);
    expect(i).toEqual({ inicial: 1, final: postLote.lsnFinalNumero });
    expect(intervaloLotes([])).toBeNull();
  });

  it('valida e monta o pedido ao Connect', () => {
    expect(validarConnect('GET', '/connectors', '')).toBeNull();
    expect(validarConnect('GET', 'connectors', '')).toContain('/');
    expect(validarConnect('GET', '/connectors', '{}')).toContain('não leva corpo');
    expect(validarConnect('PUT', '/x', '{quebrado')).toContain('JSON');
    expect(montarPedidoConnect('PUT', ' /x ', '{"a":1}')).toEqual({
      metodo: 'PUT',
      caminho: '/x',
      corpo: { a: 1 },
    });
    expect(montarPedidoConnect('GET', '/x', '')).toEqual({
      metodo: 'GET',
      caminho: '/x',
      corpo: null,
    });
  });

  it('mostra o corpo da resposta do Connect como JSON e as células do SQL', () => {
    expect(corpoResposta(postConsoleConnect)).toHaveProperty('name', 'lab-loja');
    expect(corpoResposta({ status: 500, corpo: 'erro', json: false })).toBe('erro');
    expect(celula(null)).toBe('NULL');
    expect(celula({ a: 1 })).toBe('{"a":1}');
    expect(celula(3)).toBe('3');
  });
});
