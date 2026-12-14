import { Component, DestroyRef, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EstadoWal, LeituraWal, Lote } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { TabelaSlots } from '../../../shared/ui/tabela-slots/tabela-slots';
import { WalApi } from '../wal-api';

export const SLOT_ESPIAO = 'lab_espiar';
export const INTERVALO_MS = 4000;

/** Destaca o tipo de linha do test_decoding: BEGIN, COMMIT ou a mudança de uma tabela. */
export function tipoLinhaWal(dados: string): 'begin' | 'commit' | 'mudanca' {
  if (dados.startsWith('BEGIN')) return 'begin';
  if (dados.startsWith('COMMIT')) return 'commit';
  return 'mudanca';
}

@Component({
  selector: 'app-wal-page',
  imports: [PaginaCabecalho, TabelaEndpoints, TabelaSlots],
  templateUrl: './wal-page.html',
  styles: `
    .linhas-wal {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: 3px;
      font-family: var(--fonte-mono);
      font-size: 0.78rem;
    }
    .linhas-wal li {
      display: grid;
      grid-template-columns: 9em 4em 1fr;
      gap: 8px;
      padding: 3px 6px;
      border-radius: 4px;
      word-break: break-word;
    }
    .linhas-wal [data-linha='mudanca'] {
      background: color-mix(in srgb, var(--cor-tipo) 8%, white);
      color: var(--tinta);
    }
    .linhas-wal [data-linha='begin'],
    .linhas-wal [data-linha='commit'] {
      color: var(--tinta-3);
    }
  `,
  host: { class: 'pagina', 'data-tipo': 'wal' },
})
export class WalPage {
  private readonly api = inject(WalApi);

  protected readonly estado = signal<EstadoWal | null>(null);
  protected readonly leitura = signal<LeituraWal | null>(null);
  protected readonly lote = signal<Lote | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly automatico = signal(true);
  protected readonly tipoLinha = tipoLinhaWal;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'SHOW wal_level',
      cli: 'psql -c "SHOW wal_level"',
      descricao: 'logical: o WAL guarda o suficiente para reconstruir as linhas.',
    },
    {
      endpoint: "pg_create_logical_replication_slot('lab_espiar', 'test_decoding')",
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "SELECT * FROM pg_create_logical_replication_slot('lab_espiar', 'test_decoding')"`,
      descricao: 'Cria o slot espião: a partir daqui o WAL fica retido até ser consumido.',
    },
    {
      endpoint: "pg_logical_slot_peek_changes('lab_espiar', NULL, 50)",
      cli: `psql -c "SELECT * FROM pg_logical_slot_peek_changes('lab_espiar', NULL, 50)"`,
      descricao: 'Lê as mudanças decodificadas sem consumir: o slot não avança.',
    },
    {
      endpoint: "pg_logical_slot_get_changes('lab_espiar', NULL, 50)",
      cli: `psql -c "SELECT * FROM pg_logical_slot_get_changes('lab_espiar', NULL, 50)"`,
      descricao: 'Lê e consome: o confirmed_flush_lsn avança e o WAL anterior pode ser reciclado.',
    },
    {
      endpoint: 'pg_current_wal_lsn() · pg_wal_lsn_diff(...)',
      cli: 'psql -c "SELECT slot_name, pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) FROM pg_replication_slots"',
      descricao: 'A posição atual do WAL e quanto WAL cada slot segura.',
    },
    {
      endpoint: "pg_drop_replication_slot('lab_espiar')",
      cli: `psql -c "SELECT pg_drop_replication_slot('lab_espiar')"`,
      descricao: 'Descarta o slot: o WAL que ele retinha é liberado.',
    },
  ];

  constructor() {
    this.carregar();
    const timer = setInterval(() => {
      if (this.automatico()) this.carregar(true);
    }, INTERVALO_MS);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected carregar(silencioso = false): void {
    this.api.estado(silencioso).subscribe({
      next: (r) => this.estado.set(r.dados),
      error: (e) => {
        if (!silencioso) this.erro.set(mensagemDeErro(e));
      },
    });
  }

  protected criar(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.criarEspiao());
      this.aviso.set(
        'Slot lab_espiar criado: a partir de agora o WAL fica retido até ser consumido.',
      );
    });
  }

  protected alterar(): Promise<void> {
    return this.executar(async () => {
      const estoque = 10 + Math.floor(Math.random() * 90);
      await firstValueFrom(
        this.api.alterarProduto(7, {
          nome: 'Caneca térmica Edição limitada',
          preco: '41.90',
          estoque,
        }),
      );
      this.aviso.set(`UPDATE em loja.produtos (id 7, estoque ${estoque}): agora espie o slot.`);
    });
  }

  protected gerarLote(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.lote('ALTERAR_PRODUTOS', 20));
      this.lote.set(r.dados);
      this.aviso.set('20 UPDATEs em produtos, uma transação cada: veja o WAL retido do espião.');
    });
  }

  protected espiar(): Promise<void> {
    return this.executar(async () =>
      this.leitura.set((await firstValueFrom(this.api.espiar())).dados),
    );
  }

  protected consumir(): Promise<void> {
    return this.executar(async () =>
      this.leitura.set((await firstValueFrom(this.api.consumir())).dados),
    );
  }

  protected remover(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.removerEspiao());
      this.leitura.set(null);
      this.aviso.set(
        r.dados.removido
          ? 'Slot lab_espiar descartado: o WAL foi liberado.'
          : 'O slot lab_espiar não existia.',
      );
    });
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
    try {
      await acao();
      this.carregar(true);
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
