import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ConectorResumo, DetalheConector, OffsetsConector } from '../../../core/api/modelos';
import { FluxoCdc } from '../../../core/api/fluxo-cdc';
import { mensagemDeErro } from '../../../core/util/erros';
import { EstadoConectorBadge } from '../../../shared/ui/estado-conector/estado-conector';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { AcaoConector, ConectorApi } from '../conector-api';

export const CONECTOR_PADRAO = 'lab-loja';

/** Quais ações fazem sentido em cada estado (as outras ficam desabilitadas). */
export function acoesPermitidas(estado: string | null | undefined): ReadonlySet<AcaoConector> {
  if (estado === 'RUNNING') return new Set<AcaoConector>(['pausar', 'parar']);
  if (estado === 'PAUSED') return new Set<AcaoConector>(['retomar', 'parar']);
  if (estado === 'STOPPED') return new Set<AcaoConector>(['retomar']);
  return new Set<AcaoConector>(['retomar', 'parar']);
}

@Component({
  selector: 'app-conector-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EstadoConectorBadge, VisorJson, EventoCdcCard],
  templateUrl: './conector-page.html',
  styles: `
    .config td:last-child {
      font-size: 0.8rem;
      color: var(--tinta-2);
    }
    .seletor [aria-pressed='true'] {
      border-color: var(--cor-tipo);
      color: var(--cor-tipo);
      font-weight: 700;
    }
    .eventos {
      display: grid;
      gap: 8px;
    }
  `,
  host: { class: 'pagina', 'data-tipo': 'conector' },
})
export class ConectorPage {
  private readonly api = inject(ConectorApi);
  private readonly fluxo = inject(FluxoCdc);

  protected readonly nome = signal(CONECTOR_PADRAO);
  protected readonly conectores = signal<ConectorResumo[]>([]);
  protected readonly detalhe = signal<DetalheConector | null>(null);
  protected readonly offsets = signal<OffsetsConector | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly confirmandoApagar = signal(false);

  protected readonly permitidas = computed(() => acoesPermitidas(this.detalhe()?.resumo.estado));
  protected readonly eventosClientes = computed(() => this.fluxo.eventosDe('lab.loja.clientes', 5));

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'GET /connectors/lab-loja',
      cli: 'curl -s http://localhost:28083/connectors/lab-loja',
      descricao: 'Config e tarefas do conector.',
    },
    {
      endpoint: 'GET /connectors/lab-loja/status',
      cli: 'curl -s http://localhost:28083/connectors/lab-loja/status',
      descricao: 'Estado do conector e de cada tarefa (com o stack trace quando FAILED).',
    },
    {
      endpoint: 'PUT /connectors/lab-loja/pause · resume',
      cli: 'curl -s -X PUT http://localhost:28083/connectors/lab-loja/pause',
      descricao: 'Pausa ou retoma as tarefas; a posição fica no offset e no slot.',
    },
    {
      endpoint: 'PUT /connectors/lab-loja/stop',
      cli: 'curl -s -X PUT http://localhost:28083/connectors/lab-loja/stop',
      descricao: 'Para e libera as tarefas, mantendo config e offsets (KIP-875).',
    },
    {
      endpoint: 'POST /connectors/lab-loja/restart?includeTasks=true',
      cli: "curl -s -X POST 'http://localhost:28083/connectors/lab-loja/restart?includeTasks=true'",
      descricao: 'Reinicia o conector e as tarefas (útil depois de um FAILED).',
    },
    {
      endpoint: 'GET · DELETE /connectors/lab-loja/offsets',
      cli: 'curl -s http://localhost:28083/connectors/lab-loja/offsets',
      descricao:
        'O offset guardado em lab-connect-offsets; alterar ou apagar exige o conector parado.',
    },
    {
      endpoint: 'PUT /connectors/lab-loja/config',
      cli: "curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-loja/config -d @lab-loja.json",
      descricao: 'Cria ou reaplica a config (idempotente): é só JSON, versionável.',
    },
  ];

  constructor() {
    this.fluxo.conectar();
    this.carregar();
  }

  protected carregar(): void {
    this.api
      .listar()
      .subscribe({ next: (r) => this.conectores.set(r.dados), error: () => undefined });
    this.api.detalhar(this.nome()).subscribe({
      next: (r) => this.detalhe.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected escolher(nome: string): void {
    this.nome.set(nome);
    this.offsets.set(null);
    this.confirmandoApagar.set(false);
    this.erro.set(null);
    this.aviso.set(null);
    this.carregar();
  }

  protected agir(acao: AcaoConector): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.agir(this.nome(), acao));
      this.aviso.set(`${this.nome()} agora está ${r.dados.estado ?? 'sem status'}.`);
    });
  }

  protected reiniciar(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.reiniciar(this.nome()));
      this.aviso.set('Conector e tarefas reiniciados.');
    });
  }

  protected restaurar(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.restaurar(this.nome()));
      this.aviso.set('Config do lab reaplicada (PUT /connectors/<nome>/config).');
    });
  }

  protected inserirTres(): Promise<void> {
    return this.executar(async () => {
      for (let i = 1; i <= 3; i++) {
        const sufixo = Math.random().toString(16).slice(2, 8);
        await firstValueFrom(
          this.api.inserirCliente(`Cliente pausa ${i}`, `pausa-${sufixo}@exemplo.com.br`, 'Cuiabá'),
        );
      }
      this.aviso.set(
        this.detalhe()?.resumo.estado === 'RUNNING'
          ? '3 INSERTs feitos: os eventos chegam em seguida.'
          : '3 INSERTs feitos com o conector parado: os eventos chegam quando ele voltar.',
      );
    });
  }

  protected lerOffsets(): Promise<void> {
    return this.executar(async () =>
      this.offsets.set((await firstValueFrom(this.api.offsets(this.nome()))).dados),
    );
  }

  protected apagarOffsets(): Promise<void> {
    if (!this.confirmandoApagar()) {
      this.confirmandoApagar.set(true);
      return Promise.resolve();
    }
    this.confirmandoApagar.set(false);
    return this.executar(async () => {
      await firstValueFrom(this.api.apagarOffsets(this.nome()));
      this.offsets.set(null);
      this.aviso.set(
        'Offsets apagados: ao retomar, o conector parte do slot (ou refaz o snapshot, conforme o snapshot.mode).',
      );
    });
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
    try {
      await acao();
      this.carregar();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
