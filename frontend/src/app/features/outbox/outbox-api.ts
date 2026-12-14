import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { EstadoOutbox, ModoPedido, Resultado, ResultadoPedido } from '../../core/api/modelos';

export interface PedidoRequest {
  modo: ModoPedido;
  falharAntesDePublicar: boolean;
  rollback: boolean;
}

@Service()
export class OutboxApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoOutbox>>('/v1/outbox');
  }

  criarPedido(pedido: PedidoRequest) {
    return this.http.post<Resultado<ResultadoPedido>>('/v1/outbox/pedidos', pedido);
  }
}
