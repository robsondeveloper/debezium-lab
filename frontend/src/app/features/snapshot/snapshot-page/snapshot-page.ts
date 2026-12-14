import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AnaliseTopico, EstadoSnapshot, SinalSnapshot } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { SnapshotApi } from '../snapshot-api';

export const TABELAS_SNAPSHOT = ['loja.produtos', 'loja.clientes'] as const;

/** "r: 50 · u: 10" na ordem c, u, d, r. */
export function resumirOps(porOp: Record<string, number>): string {
  return (
    ['c', 'u', 'd', 'r']
      .filter((op) => porOp[op])
      .map((op) => `${op}: ${porOp[op]}`)
      .join(' · ') || 'nenhum evento'
  );
}

@Component({
  selector: 'app-snapshot-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson],
  templateUrl: './snapshot-page.html',
  host: { class: 'pagina', 'data-tipo': 'snapshot' },
})
export class SnapshotPage {
  private readonly api = inject(SnapshotApi);
  protected readonly valorDe = valorDe;
  protected readonly marcadoDe = marcadoDe;
  protected readonly tabelas = TABELAS_SNAPSHOT;
  protected readonly resumirOps = resumirOps;

  protected readonly estado = signal<EstadoSnapshot | null>(null);
  protected readonly tabela = signal<string>('loja.produtos');
  protected readonly alterarDurante = signal(true);
  protected readonly sinal = signal<SinalSnapshot | null>(null);
  protected readonly analise = signal<AnaliseTopico | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: "INSERT INTO loja.debezium_signal ... 'execute-snapshot'",
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "INSERT INTO loja.debezium_signal VALUES ('s1', 'execute-snapshot', '{\\"data-collections\\":[\\"loja.produtos\\"],\\"type\\":\\"incremental\\"}')"`,
      descricao:
        'Sinal pela tabela: o conector vê o INSERT no WAL e começa o snapshot incremental.',
    },
    {
      endpoint: 'GET /connectors/lab-loja/config',
      cli: 'curl -s http://localhost:28083/connectors/lab-loja/config',
      descricao:
        'snapshot.mode e signal.data.collection definem como e por onde o snapshot acontece.',
    },
    {
      endpoint: 'Fetch lab.loja.produtos (do início)',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.produtos --from-beginning',
      descricao:
        'A análise lê o tópico inteiro e compara o último evento de cada chave com o banco.',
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

  protected disparar(): Promise<void> {
    return this.executar(async () => {
      this.analise.set(null);
      this.sinal.set(
        (await firstValueFrom(this.api.incremental(this.tabela(), this.alterarDurante()))).dados,
      );
    });
  }

  protected analisar(): Promise<void> {
    return this.executar(async () =>
      this.analise.set((await firstValueFrom(this.api.analisar(this.tabela()))).dados),
    );
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    try {
      await acao();
      this.carregar();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
