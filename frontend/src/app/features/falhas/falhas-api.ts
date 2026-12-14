import { HttpClient, HttpContext } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Conferencia, EstadoFalhas, Lote, Resultado } from '../../core/api/modelos';
import { SILENCIOSO } from '../../core/terminal/terminal-interceptor';

@Service()
export class FalhasApi {
  private readonly http = inject(HttpClient);

  /** Com `silencioso`, fora do terminal (a tela consulta a cada 3 s). */
  estado(silencioso = false) {
    return this.http.get<Resultado<EstadoFalhas>>('/v1/falhas', {
      context: new HttpContext().set(SILENCIOSO, silencioso),
    });
  }

  lote(quantidade: number) {
    return this.http.post<Resultado<Lote>>('/v1/eventos/lote', {
      operacao: 'ALTERAR_PRODUTOS',
      quantidade,
    });
  }

  conferir(topico: string, lsnInicial: number, lsnFinal: number) {
    return this.http.get<Resultado<Conferencia>>('/v1/falhas/conferencia', {
      params: { topico, lsnInicial, lsnFinal },
    });
  }
}
