import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { AcaoSchema, BuscaDdl, EstadoSchema, Resultado } from '../../core/api/modelos';

@Service()
export class SchemaApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoSchema>>('/v1/schema');
  }

  alterar(acao: AcaoSchema) {
    return this.http.post<Resultado<EstadoSchema>>('/v1/schema/alteracoes', { acao });
  }

  inserirCliente() {
    return this.http.post<Resultado<Record<string, unknown>>>('/v1/schema/clientes', {});
  }

  buscarDdl() {
    return this.http.get<Resultado<BuscaDdl>>('/v1/schema/ddl');
  }
}
