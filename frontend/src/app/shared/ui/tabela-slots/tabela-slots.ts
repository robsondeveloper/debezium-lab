import { Component, input } from '@angular/core';
import { Slot } from '../../../core/api/modelos';

/** Slots de replicação com o WAL que cada um retém (pg_replication_slots + pg_wal_lsn_diff). */
@Component({
  selector: 'app-tabela-slots',
  template: `
    <div class="rolagem-x" tabindex="0" role="region" [attr.aria-label]="'Tabela: ' + titulo()">
      <table class="tabela tabela--compacta">
        <caption class="sr-only">
          {{
            titulo()
          }}
        </caption>
        <thead>
          <tr>
            <th scope="col">Slot</th>
            <th scope="col">Dono</th>
            <th scope="col">Plugin</th>
            <th scope="col">Ativo</th>
            <th scope="col">LSN confirmado</th>
            <th scope="col" class="num">WAL retido</th>
            <th scope="col">wal_status</th>
          </tr>
        </thead>
        <tbody>
          @for (s of slots(); track s.nome) {
            <tr>
              <th scope="row" class="mono">{{ s.nome }}</th>
              <td>{{ s.dono }}</td>
              <td class="mono">{{ s.plugin }}</td>
              <td>
                @if (s.ativo) {
                  <span class="badge badge--ok">ativo</span>
                } @else {
                  <span class="badge badge--alerta">inativo</span>
                }
              </td>
              <td class="mono">{{ s.confirmadoLsn ?? '—' }}</td>
              <td class="num mono" [class.retido]="s.walRetidoBytes > 1024 * 1024">
                {{ s.walRetido }}
              </td>
              <td class="mono">{{ s.walStatus ?? '—' }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="7" class="vazio">Nenhum slot de replicação.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    .retido {
      color: var(--alerta);
      font-weight: 700;
    }
  `,
})
export class TabelaSlots {
  readonly slots = input.required<readonly Slot[]>();
  readonly titulo = input('slots de replicação');
}
