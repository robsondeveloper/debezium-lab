import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  ConectorResumo,
  DetalheConector,
  OffsetsConector,
  Remocao,
  Resultado,
} from '../../core/api/modelos';

export type AcaoConector = 'pausar' | 'retomar' | 'parar';

@Service()
export class ConectorApi {
  private readonly http = inject(HttpClient);

  listar() {
    return this.http.get<Resultado<ConectorResumo[]>>('/v1/conectores');
  }

  detalhar(nome: string) {
    return this.http.get<Resultado<DetalheConector>>(`/v1/conectores/${nome}`);
  }

  agir(nome: string, acao: AcaoConector) {
    return this.http.put<Resultado<ConectorResumo>>(`/v1/conectores/${nome}/${acao}`, {});
  }

  reiniciar(nome: string) {
    return this.http.post<Resultado<ConectorResumo>>(`/v1/conectores/${nome}/reiniciar`, {});
  }

  restaurar(nome: string) {
    return this.http.post<Resultado<DetalheConector>>(`/v1/conectores/${nome}/restaurar`, {});
  }

  offsets(nome: string) {
    return this.http.get<Resultado<OffsetsConector>>(`/v1/conectores/${nome}/offsets`);
  }

  apagarOffsets(nome: string) {
    return this.http.delete<Resultado<Remocao>>(`/v1/conectores/${nome}/offsets`);
  }

  /** INSERT de um cliente (para ver o evento chegar depois de retomar). */
  inserirCliente(nome: string, email: string, cidade: string) {
    return this.http.post<Resultado<unknown>>('/v1/eventos/clientes', { nome, email, cidade });
  }
}
