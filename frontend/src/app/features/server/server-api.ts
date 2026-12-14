import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { ComparacaoServer, EntradaStream, EstadoServer, Resultado } from '../../core/api/modelos';

@Service()
export class ServerApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoServer>>('/v1/server');
  }

  entradas(chave: string, quantidade = 10) {
    return this.http.get<Resultado<EntradaStream[]>>(
      `/v1/server/streams/${encodeURIComponent(chave)}`,
      {
        params: { quantidade },
      },
    );
  }

  comparar(produtoId: number) {
    return this.http.post<Resultado<ComparacaoServer>>('/v1/server/comparar', { produtoId });
  }
}
