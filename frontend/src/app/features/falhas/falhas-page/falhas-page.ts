import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Conferencia, EstadoFalhas, Lote } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { EstadoConectorBadge } from '../../../shared/ui/estado-conector/estado-conector';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { TabelaSlots } from '../../../shared/ui/tabela-slots/tabela-slots';
import { FalhasApi } from '../falhas-api';

export const INTERVALO_FALHAS_MS = 3000;
export const SLOT_PRINCIPAL = 'lab_loja';

/** WAL retido pelo slot principal (0 se ele não existir). */
export function walRetidoPrincipal(estado: Pick<EstadoFalhas, 'slots'> | null): number {
  return estado?.slots.find((s) => s.nome === SLOT_PRINCIPAL)?.walRetidoBytes ?? 0;
}

/** Junta os lotes num intervalo de LSN único (do primeiro início ao último fim). */
export function intervaloLotes(lotes: readonly Lote[]): { inicial: number; final: number } | null {
  if (!lotes.length) return null;
  return {
    inicial: Math.min(...lotes.map((l) => l.lsnInicialNumero)),
    final: Math.max(...lotes.map((l) => l.lsnFinalNumero)),
  };
}

@Component({
  selector: 'app-falhas-page',
  imports: [PaginaCabecalho, TabelaEndpoints, TabelaSlots, EstadoConectorBadge],
  templateUrl: './falhas-page.html',
  host: { class: 'pagina', 'data-tipo': 'falha' },
})
export class FalhasPage {
  private readonly api = inject(FalhasApi);

  protected readonly estado = signal<EstadoFalhas | null>(null);
  protected readonly lotes = signal<Lote[]>([]);
  protected readonly conferencia = signal<Conferencia | null>(null);
  protected readonly automatico = signal(true);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);

  protected readonly retido = computed(() => walRetidoPrincipal(this.estado()));
  protected readonly intervalo = computed(() => intervaloLotes(this.lotes()));

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'docker compose stop connect',
      cli: 'docker compose stop connect',
      descricao: 'Derruba o Kafka Connect. O backend não controla containers: este passo é seu.',
    },
    {
      endpoint: 'SELECT ... FROM pg_replication_slots',
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "SELECT slot_name, active, pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) FROM pg_replication_slots"`,
      descricao: 'Com o Connect parado, o slot lab_loja fica inativo e o WAL retido cresce.',
    },
    {
      endpoint: 'SHOW max_slot_wal_keep_size',
      cli: 'psql -c "SHOW max_slot_wal_keep_size"',
      descricao: '-1 = sem limite: o slot segura WAL até o disco encher.',
    },
    {
      endpoint: 'Fetch lab.loja.produtos (conferência)',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.produtos --from-beginning',
      descricao: 'Conta os eventos no intervalo de LSN e separa os repetidos (mesma chave e LSN).',
    },
  ];

  constructor() {
    this.carregar();
    const timer = setInterval(() => {
      if (this.automatico()) this.carregar(true);
    }, INTERVALO_FALHAS_MS);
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

  protected gerar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.lote(50));
      this.lotes.update((l) => [...l, r.dados]);
    });
  }

  protected conferir(): Promise<void> {
    const i = this.intervalo();
    if (!i) return Promise.resolve();
    return this.executar(async () =>
      this.conferencia.set(
        (await firstValueFrom(this.api.conferir('lab.loja.produtos', i.inicial, i.final))).dados,
      ),
    );
  }

  protected zerar(): void {
    this.lotes.set([]);
    this.conferencia.set(null);
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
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
