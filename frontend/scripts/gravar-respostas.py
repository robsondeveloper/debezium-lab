"""Grava respostas REAIS do backend (lab no ar) em src/app/testes/respostas-api.ts, tipadas com modelos.ts.

Uso, com o lab no ar e preparado:  python3 scripts/gravar-respostas.py [http://localhost:29080]
Algumas chamadas mudam o estado do lab (inserem clientes, criam pedidos, disparam um snapshot), como as telas fariam.
O slot espião (módulo 2) é criado e descartado no fim.
"""
import json
import sys
import time
import urllib.error
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else 'http://localhost:29080'
LIMITE_LISTA = 12  # listas longas (eventos, configs) são cortadas para o arquivo ficar legível
SUFIXO = format(int(time.time()) % 0xFFFFFF, 'x')


def chamar(metodo, caminho, corpo=None, aceitar_erro=False):
    dados = None if corpo is None else json.dumps(corpo).encode()
    req = urllib.request.Request(BASE + caminho, data=dados, method=metodo,
                                 headers={'Content-Type': 'application/json'} if dados else {})
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return json.loads(r.read() or b'null')
    except urllib.error.HTTPError as e:
        if aceitar_erro:
            return None
        raise SystemExit(f'{metodo} {caminho} → {e.code}: {e.read().decode()[:300]}')


def cortar(valor):
    if isinstance(valor, list):
        return [cortar(v) for v in valor[:LIMITE_LISTA]]
    if isinstance(valor, dict):
        return {k: cortar(v) for k, v in valor.items()}
    if isinstance(valor, str) and len(valor) > 1500:
        return valor[:1500] + '…'
    return valor


# (variável, tipo, chave usada no teste "MÉTODO /caminho-sem-query", método, caminho com query, corpo)
ITENS = [
    ('getSistemaSaude', 'Saude', 'GET', '/v1/sistema/saude', None),
    ('getSistemaStatus', 'Status', 'GET', '/v1/sistema/status', None),
    ('postSistemaPreparar', 'Preparacao', 'POST', '/v1/sistema/preparar', {}),
    ('getSistemaCredenciais', 'Credenciais', 'GET', '/v1/sistema/credenciais', None),
    ('postWalEspiao', 'Slot', 'POST', '/v1/wal/espiao', {}),
    ('putProduto', 'Produto', 'PUT', '/v1/eventos/produtos/7', {'nome': 'Caneca térmica', 'preco': '41.90', 'estoque': 33}),
    ('getWal', 'EstadoWal', 'GET', '/v1/wal', None),
    ('postWalEspiar', 'LeituraWal', 'POST', '/v1/wal/espiao/espiar', {}),
    ('postWalConsumir', 'LeituraWal', 'POST', '/v1/wal/espiao/consumir', {}),
    ('deleteWalEspiao', 'Remocao', 'DELETE', '/v1/wal/espiao', None),
    ('getConectores', 'ConectorResumo[]', 'GET', '/v1/conectores', None),
    ('getConectorLoja', 'DetalheConector', 'GET', '/v1/conectores/lab-loja', None),
    ('getConectorLojaOffsets', 'OffsetsConector', 'GET', '/v1/conectores/lab-loja/offsets', None),
    ('postCliente', 'Cliente', 'POST', '/v1/eventos/clientes',
     {'nome': 'Cliente gravado', 'email': f'gravado-{SUFIXO}@exemplo.com.br', 'cidade': 'Cuiabá'}),
    ('getClientes', 'Cliente[]', 'GET', '/v1/eventos/clientes', None),
    ('getProdutos', 'Produto[]', 'GET', '/v1/eventos/produtos', None),
    ('getIdentidade', 'IdentidadeReplica[]', 'GET', '/v1/eventos/identidade', None),
    ('getRecentesClientes', 'EventoCdc[]', 'GET', '/v1/eventos/recentes?topico=lab.loja.clientes&quantidade=5', None),
    ('getTopicosCdc', 'TopicoCdc[]', 'GET', '/v1/eventos/topicos', None),
    ('postLote', 'Lote', 'POST', '/v1/eventos/lote', {'operacao': 'ALTERAR_PRODUTOS', 'quantidade': 5}),
    ('getSnapshot', 'EstadoSnapshot', 'GET', '/v1/snapshot', None),
    ('postSnapshotIncremental', 'SinalSnapshot', 'POST', '/v1/snapshot/incremental', {'tabela': 'loja.produtos', 'alterarDurante': True}),
    ('getSnapshotAnalise', 'AnaliseTopico', 'GET', '/v1/snapshot/analise?tabela=loja.produtos', None),
    ('getTransformacoes', 'EstadoTransformacao', 'GET', '/v1/transformacoes', None),
    ('postTransformacoesComparar', 'ComparacaoSmt', 'POST', '/v1/transformacoes/comparar', {'clienteId': 3}),
    ('postOutboxPedido', 'ResultadoPedido', 'POST', '/v1/outbox/pedidos', {'modo': 'OUTBOX', 'falharAntesDePublicar': True, 'rollback': False}),
    ('getOutbox', 'EstadoOutbox', 'GET', '/v1/outbox', None),
    ('getSchema', 'EstadoSchema', 'GET', '/v1/schema', None),
    ('getSchemaDdl', 'BuscaDdl', 'GET', '/v1/schema/ddl', None),
    ('getServer', 'EstadoServer', 'GET', '/v1/server', None),
    ('getServerStream', 'EntradaStream[]', 'GET', '/v1/server/streams/lab-server.loja.produtos?quantidade=5', None),
    ('postServerComparar', 'ComparacaoServer', 'POST', '/v1/server/comparar', {'produtoId': 7}),
    ('getFalhas', 'EstadoFalhas', 'GET', '/v1/falhas', None),
    ('getConsoleBloqueios', 'Bloqueio[]', 'GET', '/v1/console/bloqueios', None),
    ('postConsoleConnect', 'RespostaConnect', 'POST', '/v1/console/connect', {'metodo': 'GET', 'caminho': '/connectors/lab-loja/status', 'corpo': None}),
    ('postConsoleSql', 'RespostaSql', 'POST', '/v1/console/sql', {'sql': 'SELECT slot_name, plugin, active FROM pg_replication_slots ORDER BY 1'}),
]


saida = []
chamada_exemplo = None
tipos = set()
chamar('DELETE', '/v1/wal/espiao', aceitar_erro=True)
lote = None
for var, tipo, metodo, caminho, corpo in ITENS:
    if var == 'getSnapshotAnalise':
        time.sleep(6)  # o snapshot incremental termina em poucos segundos
    resposta = chamar(metodo, caminho, corpo)
    if var == 'postLote':
        lote = resposta['dados']
    if var == 'getConectorLoja':
        chamada_exemplo = resposta['chamadas'][0]
    tipos.add(tipo.rstrip('[]'))
    saida.append((var, tipo, metodo, caminho.split('?')[0], cortar(resposta['dados'])))
    time.sleep(0.2)

time.sleep(2)
caminho = f"/v1/falhas/conferencia?topico=lab.loja.produtos&lsnInicial={lote['lsnInicialNumero']}&lsnFinal={lote['lsnFinalNumero']}"
saida.append(('getFalhasConferencia', 'Conferencia', 'GET', '/v1/falhas/conferencia', cortar(chamar('GET', caminho)['dados'])))
tipos.add('Conferencia')

linhas = ['// Respostas GRAVADAS do backend real (lab no ar, docker compose), só o campo `dados`, tipadas com modelos.ts:',
          '// se um DTO mudar, este arquivo deixa de compilar. Regravar: python3 scripts/gravar-respostas.py (README).',
          '// Listas longas foram cortadas em %d itens.' % LIMITE_LISTA,
          'import {', *[f'  {t},' for t in sorted(tipos | {'Chamada'})], "} from '../core/api/modelos';", '']
for var, tipo, _, _, dados in saida:
    linhas.append(f'export const {var}: {tipo} = {json.dumps(dados, ensure_ascii=False, indent=2)};')
    linhas.append('')
linhas.append(f'export const CHAMADA_EXEMPLO: Chamada = {json.dumps(chamada_exemplo, ensure_ascii=False, indent=2)};')
linhas.append('')
linhas.append('/** "MÉTODO /caminho" (sem query) → dados. */')
linhas.append('export const RESPOSTAS: Record<string, unknown> = {')
for var, _, metodo, caminho, _ in saida:
    linhas.append(f"  '{metodo} {caminho}': {var},")
linhas.append('};')
open('src/app/testes/respostas-api.ts', 'w').write('\n'.join(linhas) + '\n')
print(f'{len(saida)} respostas gravadas')
