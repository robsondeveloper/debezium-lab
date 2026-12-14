import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { EventoCdc } from '../../../core/api/modelos';
import { ROTULO_OP, classeOp, diffEvento, textoChave } from '../../../core/util/cdc';
import { formatarBytes } from '../../../core/util/formatos';
import { VisorJson } from '../visor-json/visor-json';

/** Um evento de CDC separado: op, chave, before × after (mudanças destacadas), source e o JSON cru. */
@Component({
  selector: 'app-evento-cdc',
  imports: [DatePipe, VisorJson],
  template: `
    @let e = evento();
    <article class="evento" [attr.aria-label]="'Evento ' + e.id">
      <header class="evento__topo">
        @if (e.formato === 'TOMBSTONE') {
          <span class="badge">tombstone</span>
        } @else if (e.op) {
          <span [class]="classe()">{{ rotuloOp[e.op] }}</span>
        } @else {
          <span class="badge badge--tipo">{{ e.formato.toLowerCase() }}</span>
        }
        <code>{{ e.topico }}-{{ e.particao }} · offset {{ e.offset }}</code>
        <span class="fraco">chave {{ chave() }}</span>
        <span class="fraco"
          >{{ formatarBytes(e.bytes) }}{{ e.schemas ? ' · com schema' : '' }}</span
        >
        <span class="fraco">{{ e.timestamp | date: 'HH:mm:ss.SSS' }}</span>
      </header>

      @if (e.formato === 'TOMBSTONE') {
        <p class="pequeno">
          Valor nulo: diz à compactação do Kafka que a chave {{ chave() }} pode ser apagada.
        </p>
      } @else if (linhas().length) {
        <div
          class="rolagem-x"
          tabindex="0"
          role="region"
          [attr.aria-label]="'Campos do evento ' + e.id"
        >
          <table class="tabela tabela--compacta">
            <thead>
              <tr>
                <th scope="col">Campo</th>
                @if (mostrarBefore()) {
                  <th scope="col">before</th>
                }
                <th scope="col">{{ e.formato === 'ENVELOPE' ? 'after' : 'valor' }}</th>
              </tr>
            </thead>
            <tbody>
              @for (l of linhas(); track l.campo) {
                <tr [class.mudou]="l.mudou">
                  <th scope="row" class="mono">{{ l.campo }}</th>
                  @if (mostrarBefore()) {
                    <td class="mono">{{ l.antes }}</td>
                  }
                  <td class="mono">{{ l.depois }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (e.formato === 'ENVELOPE' && !e.before && e.op === 'u') {
          <p class="pequeno">
            <strong>before nulo:</strong> a tabela usa REPLICA IDENTITY DEFAULT; o WAL só guarda a
            chave antiga quando ela muda.
          </p>
        }
      }

      @if (e.source; as s) {
        <p class="fonte mono">
          source: {{ s.conector }} · {{ s.schema }}.{{ s.tabela }} · lsn {{ s.lsnTexto ?? '—' }} ·
          txId {{ s.txId ?? '—' }} · snapshot={{ s.snapshot }}
        </p>
      }
      @if (headers().length) {
        <p class="fonte mono">headers: {{ headers().join(' · ') }}</p>
      }
      @if (e.cru) {
        <app-visor-json [valor]="cru()" rotulo="valor cru" />
      }
    </article>
  `,
  styles: `
    .evento {
      display: grid;
      gap: 8px;
      padding: 10px 12px;
      border: 1px solid var(--linha);
      border-left: 4px solid var(--cor-tipo);
      border-radius: var(--raio);
      background: var(--superficie);
      min-width: 0;
    }
    .evento__topo {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;
      font-size: 0.82rem;
    }
    .fonte {
      margin: 0;
      font-size: 0.74rem;
      color: var(--tinta-3);
      word-break: break-word;
    }
    .pequeno {
      margin: 0;
      font-size: 0.82rem;
      color: var(--tinta-2);
    }
    tr.mudou td {
      background: var(--alerta-fundo);
      font-weight: 700;
    }
  `,
})
export class EventoCdcCard {
  readonly evento = input.required<EventoCdc>();

  protected readonly rotuloOp = ROTULO_OP;
  protected readonly formatarBytes = formatarBytes;
  protected readonly classe = computed(() => classeOp(this.evento().op));
  protected readonly chave = computed(() => textoChave(this.evento().chave));
  protected readonly linhas = computed(() => diffEvento(this.evento()));
  protected readonly mostrarBefore = computed(() => this.evento().formato === 'ENVELOPE');
  protected readonly headers = computed(() =>
    Object.entries(this.evento().headers ?? {})
      .filter(([k]) => !k.startsWith('__debezium.context'))
      .map(([k, v]) => `${k}=${v}`),
  );
  protected readonly cru = computed(() => {
    const cru = this.evento().cru;
    try {
      return cru ? JSON.parse(cru) : null;
    } catch {
      return cru;
    }
  });
}
