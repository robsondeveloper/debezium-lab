import { HttpClient, HttpContext } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  EstadoWal,
  LeituraWal,
  Lote,
  OperacaoLote,
  Produto,
  Remocao,
  Resultado,
  Slot,
} from '../../core/api/modelos';
import { SILENCIOSO } from '../../core/terminal/terminal-interceptor';

@Service()
export class WalApi {
  private readonly http = inject(HttpClient);

  /** wal_level, LSN atual, segmento e slots. Com `silencioso`, fora do terminal (atualização automática). */
  estado(silencioso = false) {
    return this.http.get<Resultado<EstadoWal>>('/v1/wal', {
      context: new HttpContext().set(SILENCIOSO, silencioso),
    });
  }

  criarEspiao() {
    return this.http.post<Resultado<Slot>>('/v1/wal/espiao', {});
  }

  espiar() {
    return this.http.post<Resultado<LeituraWal>>('/v1/wal/espiao/espiar', {});
  }

  consumir() {
    return this.http.post<Resultado<LeituraWal>>('/v1/wal/espiao/consumir', {});
  }

  removerEspiao() {
    return this.http.delete<Resultado<Remocao>>('/v1/wal/espiao');
  }

  /** UPDATE num produto (gera mudança no WAL). */
  alterarProduto(id: number, produto: Pick<Produto, 'nome' | 'preco' | 'estoque'>) {
    return this.http.put<Resultado<Produto>>(`/v1/eventos/produtos/${id}`, produto);
  }

  lote(operacao: OperacaoLote, quantidade: number) {
    return this.http.post<Resultado<Lote>>('/v1/eventos/lote', { operacao, quantidade });
  }
}
