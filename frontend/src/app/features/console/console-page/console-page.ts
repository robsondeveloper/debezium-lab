import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Bloqueio, RespostaConnect, Tabela } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { ConsoleApi, MetodoConnect, PedidoConnect } from '../console-api';

export const METODOS: readonly MetodoConnect[] = ['GET', 'POST', 'PUT', 'DELETE'];

export interface ExemploConnect {
  rotulo: string;
  metodo: MetodoConnect;
  caminho: string;
  corpo: string;
}

export const EXEMPLOS_CONNECT: readonly ExemploConnect[] = [
  { rotulo: 'Versão do worker', metodo: 'GET', caminho: '/', corpo: '' },
  { rotulo: 'Plugins', metodo: 'GET', caminho: '/connector-plugins', corpo: '' },
  {
    rotulo: 'Tópicos do lab-loja',
    metodo: 'GET',
    caminho: '/connectors/lab-loja/topics',
    corpo: '',
  },
  { rotulo: 'Status de todos', metodo: 'GET', caminho: '/connectors?expand=status', corpo: '' },
  {
    rotulo: 'Validar uma config',
    metodo: 'PUT',
    caminho:
      '/connector-plugins/io.debezium.connector.postgresql.PostgresConnector/config/validate',
    corpo:
      '{\n  "connector.class": "io.debezium.connector.postgresql.PostgresConnector",\n  "topic.prefix": "teste"\n}',
  },
  {
    rotulo: 'Apagar fora do lab (bloqueado)',
    metodo: 'DELETE',
    caminho: '/connectors/producao',
    corpo: '',
  },
];

export const EXEMPLOS_SQL: readonly { rotulo: string; sql: string }[] = [
  {
    rotulo: 'Quem replica agora',
    sql: 'SELECT pid, application_name, state, sent_lsn, flush_lsn FROM pg_stat_replication',
  },
  {
    rotulo: 'Slots',
    sql: 'SELECT slot_name, plugin, active, confirmed_flush_lsn, wal_status FROM pg_replication_slots',
  },
  {
    rotulo: 'Publications',
    sql: 'SELECT pubname, schemaname, tablename FROM pg_publication_tables ORDER BY 1, 3',
  },
  {
    rotulo: 'Estatística dos slots',
    sql: 'SELECT slot_name, spill_txns, spill_bytes, total_txns, total_bytes FROM pg_stat_replication_slots',
  },
  { rotulo: 'ALTER SYSTEM (bloqueado)', sql: "ALTER SYSTEM SET wal_level = 'replica'" },
];

/** Problema do pedido ao Connect (null = pode enviar). O corpo, se houver, precisa ser JSON. */
export function validarConnect(
  metodo: MetodoConnect,
  caminho: string,
  corpo: string,
): string | null {
  if (!caminho.startsWith('/')) return 'O caminho começa com /.';
  if (corpo.trim()) {
    if (metodo === 'GET' || metodo === 'DELETE') return `${metodo} não leva corpo.`;
    try {
      JSON.parse(corpo);
    } catch {
      return 'O corpo não é um JSON válido.';
    }
  }
  return null;
}

export function montarPedidoConnect(
  metodo: MetodoConnect,
  caminho: string,
  corpo: string,
): PedidoConnect {
  return { metodo, caminho: caminho.trim(), corpo: corpo.trim() ? JSON.parse(corpo) : null };
}

/** O corpo da resposta como JSON quando dá (senão o texto). */
export function corpoResposta(resposta: RespostaConnect): unknown {
  if (!resposta.json) return resposta.corpo;
  try {
    return JSON.parse(resposta.corpo);
  } catch {
    return resposta.corpo;
  }
}

/** Texto de uma célula da tabela de resultado. */
export function celula(valor: unknown): string {
  if (valor === null || valor === undefined) return 'NULL';
  return typeof valor === 'object' ? JSON.stringify(valor) : String(valor);
}

@Component({
  selector: 'app-console-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson],
  templateUrl: './console-page.html',
  host: { class: 'pagina', 'data-tipo': 'api' },
})
export class ConsolePage {
  private readonly api = inject(ConsoleApi);
  protected readonly valorDe = valorDe;
  protected readonly metodos = METODOS;
  protected readonly exemplosConnect = EXEMPLOS_CONNECT;
  protected readonly exemplosSql = EXEMPLOS_SQL;
  protected readonly celula = celula;
  protected readonly corpoResposta = corpoResposta;

  protected readonly metodo = signal<MetodoConnect>('GET');
  protected readonly caminho = signal('/connectors/lab-loja/status');
  protected readonly corpo = signal('');
  protected readonly problemaConnect = computed(() =>
    validarConnect(this.metodo(), this.caminho(), this.corpo()),
  );
  protected readonly respostaConnect = signal<RespostaConnect | null>(null);
  protected readonly erroConnect = signal<string | null>(null);

  protected readonly sql = signal(EXEMPLOS_SQL[0].sql);
  protected readonly tabela = signal<Tabela | null>(null);
  protected readonly erroSql = signal<string | null>(null);

  protected readonly bloqueios = signal<Bloqueio[]>([]);
  protected readonly ocupado = signal(false);

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'API REST do Kafka Connect',
      cli: 'curl -s http://localhost:28083/connectors/lab-loja/status',
      descricao:
        'O console repassa método, caminho e corpo para o Connect e mostra a resposta crua.',
    },
    {
      endpoint: 'SQL como lab_admin no banco loja',
      cli: 'docker exec -it debezium-lab-postgres psql -U lab_admin -d loja',
      descricao: 'Até 200 linhas por consulta; avisos (NOTICE) aparecem junto.',
    },
    {
      endpoint: 'GET /v1/console/bloqueios',
      cli: 'curl -s http://localhost:29080/v1/console/bloqueios',
      descricao: 'O que o console recusa (403), por quê e como fazer do jeito certo.',
    },
  ];

  constructor() {
    this.api
      .bloqueios()
      .subscribe({ next: (r) => this.bloqueios.set(r.dados), error: () => undefined });
  }

  protected usarExemplo(e: ExemploConnect): void {
    this.metodo.set(e.metodo);
    this.caminho.set(e.caminho);
    this.corpo.set(e.corpo);
  }

  protected async enviarConnect(): Promise<void> {
    if (this.problemaConnect()) return;
    this.ocupado.set(true);
    this.erroConnect.set(null);
    this.respostaConnect.set(null);
    try {
      const r = await firstValueFrom(
        this.api.connect(montarPedidoConnect(this.metodo(), this.caminho(), this.corpo())),
      );
      this.respostaConnect.set(r.dados);
    } catch (e) {
      this.erroConnect.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }

  protected async executarSql(): Promise<void> {
    if (!this.sql().trim()) return;
    this.ocupado.set(true);
    this.erroSql.set(null);
    this.tabela.set(null);
    try {
      this.tabela.set((await firstValueFrom(this.api.sql(this.sql()))).dados.tabela);
    } catch (e) {
      this.erroSql.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
