import { HttpClient, HttpContext } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Credenciais, Preparacao, Resultado, Saude, Status } from '../../core/api/modelos';
import { SILENCIOSO } from '../../core/terminal/terminal-interceptor';

@Service()
export class SistemaApi {
  private readonly http = inject(HttpClient);

  /** Saúde resumida (estado, versão, detalhe): silenciosa, fora do terminal, como o badge. */
  saude() {
    return this.http.get<Resultado<Saude>>('/v1/sistema/saude', {
      context: new HttpContext().set(SILENCIOSO, true),
    });
  }

  status() {
    return this.http.get<Resultado<Status>>('/v1/sistema/status');
  }

  /** POST sempre com corpo JSON: o backend responde 415 a POST sem Content-Type. */
  preparar() {
    return this.http.post<Resultado<Preparacao>>('/v1/sistema/preparar', {});
  }

  recriar() {
    return this.http.post<Resultado<Preparacao>>('/v1/sistema/recriar', {});
  }

  credenciais() {
    return this.http.get<Resultado<Credenciais>>('/v1/sistema/credenciais');
  }
}
