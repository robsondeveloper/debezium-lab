import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  DestinoEvento,
  EstadoOutbox,
  ModoPedido,
  ResultadoPedido,
} from '../../../core/api/modelos';
import { FluxoCdc } from '../../../core/api/fluxo-cdc';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe } from '../../../core/util/eventos-dom';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { OutboxApi } from '../outbox-api';

export const TOPICO_OUTBOX = 'lab.outbox.pedido';

export const ROTULO_DESTINO: Record<DestinoEvento, string> = {
  PUBLICADO: 'evento publicado',
  PERDIDO: 'evento PERDIDO',
  VIA_CDC: 'evento via CDC',
  NENHUM: 'nada (rollback)',
};

/** Classe do badge do destino: perdido é o problema que o outbox resolve. */
export function classeDestino(destino: DestinoEvento): string {
  if (destino === 'PERDIDO') return 'badge badge--perigo';
  if (destino === 'NENHUM') return 'badge';
  return 'badge badge--ok';
}

@Component({
  selector: 'app-outbox-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EventoCdcCard],
  templateUrl: './outbox-page.html',
  styles: `
    .eventos {
      display: grid;
      gap: 8px;
    }
    .modos [aria-pressed='true'] {
      border-color: var(--cor-tipo);
      color: var(--cor-tipo);
      font-weight: 700;
    }
  `,
  host: { class: 'pagina', 'data-tipo': 'outbox' },
})
export class OutboxPage {
  private readonly api = inject(OutboxApi);
  private readonly fluxo = inject(FluxoCdc);
  protected readonly marcadoDe = marcadoDe;
  protected readonly rotuloDestino = ROTULO_DESTINO;
  protected readonly classeDestino = classeDestino;

  protected readonly estado = signal<EstadoOutbox | null>(null);
  protected readonly modo = signal<ModoPedido>('DUAL_WRITE');
  protected readonly falhar = signal(false);
  protected readonly rollback = signal(false);
  protected readonly resultados = signal<ResultadoPedido[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly eventos = computed(() => this.fluxo.eventosDe(TOPICO_OUTBOX, 5));

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'BEGIN · INSERT pedidos · INSERT outbox · COMMIT',
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "SELECT id, aggregatetype, aggregateid, type FROM loja.outbox ORDER BY id DESC LIMIT 5"`,
      descricao: 'Pedido e evento na mesma transação: ou os dois existem, ou nenhum.',
    },
    {
      endpoint: 'Produce lab.outbox.pedido (dual write)',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:19092 --topic lab.outbox.pedido',
      descricao:
        'No dual write o backend publica direto, depois do COMMIT: se cair antes, o evento some.',
    },
    {
      endpoint: 'GET /connectors/lab-outbox/config',
      cli: 'curl -s http://localhost:28083/connectors/lab-outbox/config',
      descricao: 'O EventRouter: roteia por aggregatetype, chave aggregateid, header tipoEvento.',
    },
    {
      endpoint: 'Fetch lab.outbox.pedido',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.outbox.pedido --from-beginning --property print.headers=true',
      descricao: 'A conciliação lê o tópico inteiro e procura um evento para cada pedido.',
    },
  ];

  constructor() {
    this.fluxo.conectar();
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => this.estado.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected escolherModo(modo: ModoPedido): void {
    this.modo.set(modo);
    if (modo === 'DUAL_WRITE') this.rollback.set(false);
  }

  protected async criar(): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    try {
      const r = await firstValueFrom(
        this.api.criarPedido({
          modo: this.modo(),
          falharAntesDePublicar: this.falhar(),
          rollback: this.rollback(),
        }),
      );
      this.resultados.update((lista) => [r.dados, ...lista].slice(0, 6));
      setTimeout(() => this.carregar(), 1500);
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
