import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { ComparacaoSmt, EstadoTransformacao, Resultado } from '../../core/api/modelos';

@Service()
export class TransformacoesApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoTransformacao>>('/v1/transformacoes');
  }

  alterar(mascararEmail: boolean, schemasJson: boolean) {
    return this.http.put<Resultado<EstadoTransformacao>>('/v1/transformacoes', {
      mascararEmail,
      schemasJson,
    });
  }

  comparar(clienteId: number) {
    return this.http.post<Resultado<ComparacaoSmt>>('/v1/transformacoes/comparar', { clienteId });
  }
}
