import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  Cliente,
  EventoCdc,
  IdentidadeReplica,
  ModoIdentidade,
  Produto,
  Remocao,
  Resultado,
  TopicoCdc,
} from '../../core/api/modelos';

export type DadosCliente = Pick<Cliente, 'nome' | 'email' | 'cidade'>;
export type DadosProduto = Pick<Produto, 'nome' | 'preco' | 'estoque'>;

@Service()
export class EventosApi {
  private readonly http = inject(HttpClient);

  recentes(topico: string, quantidade = 30) {
    return this.http.get<Resultado<EventoCdc[]>>('/v1/eventos/recentes', {
      params: { topico, quantidade },
    });
  }

  topicos() {
    return this.http.get<Resultado<TopicoCdc[]>>('/v1/eventos/topicos');
  }

  clientes() {
    return this.http.get<Resultado<Cliente[]>>('/v1/eventos/clientes');
  }

  inserirCliente(dados: DadosCliente) {
    return this.http.post<Resultado<Cliente>>('/v1/eventos/clientes', dados);
  }

  alterarCliente(id: number, dados: DadosCliente) {
    return this.http.put<Resultado<Cliente>>(`/v1/eventos/clientes/${id}`, dados);
  }

  removerCliente(id: number) {
    return this.http.delete<Resultado<Remocao>>(`/v1/eventos/clientes/${id}`);
  }

  produtos() {
    return this.http.get<Resultado<Produto[]>>('/v1/eventos/produtos');
  }

  alterarProduto(id: number, dados: DadosProduto) {
    return this.http.put<Resultado<Produto>>(`/v1/eventos/produtos/${id}`, dados);
  }

  identidade() {
    return this.http.get<Resultado<IdentidadeReplica[]>>('/v1/eventos/identidade');
  }

  alterarIdentidade(tabela: string, modo: ModoIdentidade) {
    return this.http.put<Resultado<IdentidadeReplica>>(`/v1/eventos/identidade/${tabela}`, {
      modo,
    });
  }
}
