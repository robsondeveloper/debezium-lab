import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ComparacaoServer, EntradaStream, EstadoServer } from '../../../core/api/modelos';
import { ROTULO_OP, classeOp } from '../../../core/util/cdc';
import { mensagemDeErro } from '../../../core/util/erros';
import { numeroDe } from '../../../core/util/eventos-dom';
import { formatarBytes } from '../../../core/util/formatos';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { ServerApi } from '../server-api';

export const STREAM_PRODUTOS = 'lab-server.loja.produtos';

/** Valor de uma entrada como JSON (ou o texto, se não for JSON). */
export function valorEntrada(entrada: Pick<EntradaStream, 'valor'>): unknown {
  if (!entrada.valor) return null;
  try {
    return JSON.parse(entrada.valor);
  } catch {
    return entrada.valor;
  }
}

@Component({
  selector: 'app-server-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EventoCdcCard, VisorJson, DatePipe],
  templateUrl: './server-page.html',
  host: { class: 'pagina', 'data-tipo': 'server' },
})
export class ServerPage {
  private readonly api = inject(ServerApi);
  protected readonly numeroDe = numeroDe;
  protected readonly formatarBytes = formatarBytes;
  protected readonly rotuloOp = ROTULO_OP;
  protected readonly classeOp = classeOp;
  protected readonly valorEntrada = valorEntrada;

  protected readonly estado = signal<EstadoServer | null>(null);
  protected readonly stream = signal(STREAM_PRODUTOS);
  protected readonly entradas = signal<EntradaStream[]>([]);
  protected readonly produtoId = signal(7);
  protected readonly comparacao = signal<ComparacaoServer | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'XINFO STREAM lab-server.loja.produtos',
      cli: 'docker exec -it debezium-lab-valkey valkey-cli XINFO STREAM lab-server.loja.produtos',
      descricao: 'Tamanho do stream, primeira e última entrada.',
    },
    {
      endpoint: 'XREVRANGE lab-server.loja.produtos + - COUNT 10',
      cli: 'docker exec -it debezium-lab-valkey valkey-cli XRANGE lab-server.loja.produtos - + COUNT 10',
      descricao: 'As entradas: cada uma tem os campos key e value (o evento em JSON).',
    },
    {
      endpoint: 'HGETALL metadata:debezium:offsets',
      cli: 'docker exec -it debezium-lab-valkey valkey-cli HGETALL metadata:debezium:offsets',
      descricao: 'O Debezium Server guarda o offset (LSN) no próprio Valkey.',
    },
    {
      endpoint: 'GET /q/health (Debezium Server)',
      cli: 'docker compose exec debezium-server curl -s http://localhost:8080/q/health',
      descricao: 'Saúde do Debezium Server (só na rede interna do compose).',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => this.estado.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
    this.lerEntradas(this.stream());
  }

  protected lerEntradas(chave: string): void {
    this.stream.set(chave);
    this.api.entradas(chave, 10).subscribe({
      next: (r) => this.entradas.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected async comparar(): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    try {
      this.comparacao.set((await firstValueFrom(this.api.comparar(this.produtoId()))).dados);
      this.carregar();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
