import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Bloqueio, RespostaConnect, RespostaSql, Resultado } from '../../core/api/modelos';

export type MetodoConnect = 'GET' | 'POST' | 'PUT' | 'DELETE';

export interface PedidoConnect {
  metodo: MetodoConnect;
  caminho: string;
  corpo: unknown;
}

@Service()
export class ConsoleApi {
  private readonly http = inject(HttpClient);

  bloqueios() {
    return this.http.get<Resultado<Bloqueio[]>>('/v1/console/bloqueios');
  }

  /** Requisição livre à API do Connect (erros do Connect voltam com o status; bloqueios com 403). */
  connect(pedido: PedidoConnect) {
    return this.http.post<Resultado<RespostaConnect>>('/v1/console/connect', pedido);
  }

  sql(sql: string) {
    return this.http.post<Resultado<RespostaSql>>('/v1/console/sql', { sql });
  }
}
