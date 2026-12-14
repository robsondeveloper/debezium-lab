import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import {
  Credenciais,
  EstadoSaude,
  Preparacao,
  Saude,
  SituacaoPasso,
  Status,
} from '../../../core/api/modelos';
import { ServidorStatus } from '../../../core/api/servidor-status';
import { GRUPOS, GrupoModulo, MODULOS, ModuloLab } from '../../../core/modulos';
import { mensagemDeErro } from '../../../core/util/erros';
import { BotaoCopiar } from '../../../shared/ui/botao-copiar/botao-copiar';
import { EstadoConectorBadge } from '../../../shared/ui/estado-conector/estado-conector';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { TabelaSlots } from '../../../shared/ui/tabela-slots/tabela-slots';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { TipoTag } from '../../../shared/ui/tipo-tag/tipo-tag';
import { SistemaApi } from '../sistema-api';

export const ROTULO_SITUACAO: Record<SituacaoPasso, string> = {
  CRIADO: 'criado',
  JA_EXISTIA: 'já existia',
  ATUALIZADO: 'atualizado',
};

export const ROTULO_ESTADO: Record<EstadoSaude, string> = {
  ATIVO: 'ativo',
  DEGRADADO: 'degradado',
  INDISPONIVEL: 'indisponível',
};

/** Contagem dos passos da preparação por situação. */
export function resumirPassos(preparacao: Preparacao): Record<SituacaoPasso, number> {
  const resumo: Record<SituacaoPasso, number> = { CRIADO: 0, JA_EXISTIA: 0, ATUALIZADO: 0 };
  for (const passo of preparacao.passos) resumo[passo.situacao]++;
  return resumo;
}

/** Classe do badge para o estado de saúde. */
export function classeEstado(estado: EstadoSaude | 'INDISPONIVEL' | 'ATIVO'): string {
  if (estado === 'ATIVO') return 'badge badge--ok';
  if (estado === 'DEGRADADO') return 'badge badge--alerta';
  return 'badge badge--perigo';
}

/** Total de eventos nos tópicos de CDC. */
export function totalEventos(status: Pick<Status, 'topicos'>): number {
  return status.topicos.reduce((soma, t) => soma + t.mensagens, 0);
}

/** Módulos agrupados na ordem de GRUPOS (grupos vazios ficam de fora). */
export function modulosPorGrupo(
  modulos: readonly ModuloLab[],
  grupos: readonly GrupoModulo[] = GRUPOS,
): { grupo: GrupoModulo; modulos: ModuloLab[] }[] {
  return grupos
    .map((grupo) => ({ grupo, modulos: modulos.filter((m) => m.grupo === grupo) }))
    .filter((g) => g.modulos.length > 0);
}

@Component({
  selector: 'app-inicio-page',
  imports: [
    PaginaCabecalho,
    TabelaEndpoints,
    TipoTag,
    RouterLink,
    BotaoCopiar,
    TabelaSlots,
    EstadoConectorBadge,
  ],
  templateUrl: './inicio-page.html',
  styleUrl: './inicio-page.scss',
  host: { class: 'pagina', 'data-tipo': 'sistema' },
})
export class InicioPage {
  private readonly api = inject(SistemaApi);
  private readonly servidor = inject(ServidorStatus);

  protected readonly gruposModulos = modulosPorGrupo(MODULOS.filter((m) => m.rota !== ''));
  protected readonly saude = signal<Saude | null>(null);
  protected readonly status = signal<Status | null>(null);
  protected readonly carregando = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly preparacao = signal<{ titulo: string; dados: Preparacao } | null>(null);
  protected readonly confirmandoRecriar = signal(false);
  protected readonly credenciais = signal<Credenciais | null>(null);

  protected readonly rotuloSituacao = ROTULO_SITUACAO;
  protected readonly rotuloEstado = ROTULO_ESTADO;
  protected readonly classeEstado = classeEstado;

  protected readonly eventos = computed(() => {
    const s = this.status();
    return s ? totalEventos(s) : 0;
  });
  protected readonly resumoPreparacao = computed(() => {
    const p = this.preparacao();
    return p ? resumirPassos(p.dados) : null;
  });

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'GET /',
      cli: 'curl -s http://localhost:28083/',
      descricao: 'Versão do worker do Kafka Connect (e o id do cluster Kafka que ele usa).',
    },
    {
      endpoint: 'GET /connector-plugins',
      cli: 'curl -s http://localhost:28083/connector-plugins',
      descricao: 'Plugins instalados no worker: o PostgresConnector do Debezium e a versão dele.',
    },
    {
      endpoint: 'GET /connectors?expand=status&expand=info',
      cli: "curl -s 'http://localhost:28083/connectors?expand=status&expand=info'",
      descricao: 'Todos os conectores, com a config e o estado de cada tarefa.',
    },
    {
      endpoint: 'SELECT ... FROM pg_replication_slots',
      cli: 'docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "SELECT * FROM pg_replication_slots"',
      descricao: 'Os slots: quem está conectado (active), o LSN confirmado e o WAL retido.',
    },
    {
      endpoint: 'CREATE PUBLICATION · PUT /connectors/<nome>/config',
      cli: 'docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "CREATE PUBLICATION lab_loja FOR TABLE loja.clientes, ..."',
      descricao:
        'Preparar dados: publications, REPLICA IDENTITY e os conectores, de forma idempotente.',
    },
    {
      endpoint: 'PUT .../stop · DELETE .../offsets · DELETE /connectors/<nome>',
      cli: 'curl -s -X DELETE http://localhost:28083/connectors/lab-loja/offsets',
      descricao:
        'Recriar: para os conectores, apaga offsets, slots, publications e tópicos, e prepara de novo.',
    },
  ];

  constructor() {
    this.carregar();
    this.api
      .credenciais()
      .subscribe({ next: (r) => this.credenciais.set(r.dados), error: () => undefined });
  }

  protected carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.api.saude().subscribe({ next: (r) => this.saude.set(r.dados), error: () => undefined });
    this.api.status().subscribe({
      next: (r) => {
        this.status.set(r.dados);
        this.carregando.set(false);
      },
      error: (e) => {
        this.erro.set(mensagemDeErro(e));
        this.carregando.set(false);
      },
    });
  }

  protected async preparar(): Promise<void> {
    await this.executar('Preparar dados', () => firstValueFrom(this.api.preparar()));
  }

  protected async recriar(): Promise<void> {
    if (!this.confirmandoRecriar()) {
      this.confirmandoRecriar.set(true);
      return;
    }
    this.confirmandoRecriar.set(false);
    await this.executar('Recriar do zero', () => firstValueFrom(this.api.recriar()));
  }

  private async executar(
    titulo: string,
    acao: () => Promise<{ dados: Preparacao }>,
  ): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.preparacao.set(null);
    try {
      const r = await acao();
      this.preparacao.set({ titulo, dados: r.dados });
      this.carregar();
      this.servidor.verificar();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
