import { Component, computed, input } from '@angular/core';
import { EstadoConector } from '../../../core/api/modelos';
import { classeEstadoConector } from '../../../core/util/cdc';

/** Badge com o estado de um conector ou tarefa (RUNNING, PAUSED, STOPPED, FAILED...). */
@Component({
  selector: 'app-estado-conector',
  template: `<span [class]="classe()">{{ estado() ?? 'sem status' }}</span>`,
})
export class EstadoConectorBadge {
  readonly estado = input.required<EstadoConector | null>();
  protected readonly classe = computed(() => classeEstadoConector(this.estado()));
}
