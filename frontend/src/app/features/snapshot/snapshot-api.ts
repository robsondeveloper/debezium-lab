import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { AnaliseTopico, EstadoSnapshot, Resultado, SinalSnapshot } from '../../core/api/modelos';

@Service()
export class SnapshotApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoSnapshot>>('/v1/snapshot');
  }

  incremental(tabela: string, alterarDurante: boolean) {
    return this.http.post<Resultado<SinalSnapshot>>('/v1/snapshot/incremental', {
      tabela,
      alterarDurante,
    });
  }

  analisar(tabela: string) {
    return this.http.get<Resultado<AnaliseTopico>>('/v1/snapshot/analise', { params: { tabela } });
  }
}
