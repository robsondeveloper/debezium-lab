import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ComparacaoSmt, EstadoTransformacao } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { formatarBytes } from '../../../core/util/formatos';
import { numeroDe } from '../../../core/util/eventos-dom';
import { EstadoConectorBadge } from '../../../shared/ui/estado-conector/estado-conector';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { TransformacoesApi } from '../transformacoes-api';

/** Quanto o evento transformado encolheu, em % (0 se não der para calcular). */
export function reducaoPercentual(original: number, transformado: number): number {
  if (original <= 0) return 0;
  return Math.round((1 - transformado / original) * 100);
}

@Component({
  selector: 'app-transformacoes-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EventoCdcCard, EstadoConectorBadge],
  templateUrl: './transformacoes-page.html',
  host: { class: 'pagina', 'data-tipo': 'smt' },
})
export class TransformacoesPage {
  private readonly api = inject(TransformacoesApi);
  protected readonly numeroDe = numeroDe;
  protected readonly formatarBytes = formatarBytes;

  protected readonly estado = signal<EstadoTransformacao | null>(null);
  protected readonly clienteId = signal(3);
  protected readonly comparacao = signal<ComparacaoSmt | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly reducao = computed(() => {
    const c = this.comparacao();
    return c ? reducaoPercentual(c.bytesOriginal, c.bytesTransformado) : 0;
  });

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'GET /connectors/lab-transformado/config',
      cli: 'curl -s http://localhost:28083/connectors/lab-transformado/config',
      descricao:
        'A cadeia de transforms: unwrap, renomear tópico, filtro de tombstones e a máscara.',
    },
    {
      endpoint: 'PUT /connectors/lab-transformado/config',
      cli: "curl -s -X PUT -H 'Content-Type: application/json' http://localhost:28083/connectors/lab-transformado/config -d @config.json",
      descricao:
        'Liga ou desliga a máscara e o schema no JSON: o conector reinicia com a nova config.',
    },
    {
      endpoint: 'Fetch lab-transformado.clientes',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab-transformado.clientes',
      descricao: 'O evento plano, sem envelope, no tópico renomeado.',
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
  }

  protected alterar(mascararEmail: boolean, schemasJson: boolean): Promise<void> {
    return this.executar(async () => {
      this.estado.set((await firstValueFrom(this.api.alterar(mascararEmail, schemasJson))).dados);
      this.aviso.set('Config aplicada: o conector lab-transformado voltou a RUNNING.');
    });
  }

  protected comparar(): Promise<void> {
    return this.executar(async () =>
      this.comparacao.set((await firstValueFrom(this.api.comparar(this.clienteId()))).dados),
    );
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
    try {
      await acao();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
