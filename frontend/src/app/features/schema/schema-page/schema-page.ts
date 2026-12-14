import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AcaoSchema, BuscaDdl, EstadoSchema } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { SchemaApi } from '../schema-api';

export const DDL_ACAO: Record<AcaoSchema, string> = {
  ADICIONAR_TELEFONE: 'ALTER TABLE loja.clientes ADD COLUMN telefone text',
  ALTERAR_TIPO_TELEFONE: 'ALTER TABLE loja.clientes ALTER COLUMN telefone TYPE varchar(20)',
  REMOVER_TELEFONE: 'ALTER TABLE loja.clientes DROP COLUMN telefone',
};

/** Ações possíveis no estado atual: só adicionar sem a coluna; alterar ou remover com ela. */
export function acoesSchema(temTelefone: boolean): AcaoSchema[] {
  return temTelefone ? ['ALTERAR_TIPO_TELEFONE', 'REMOVER_TELEFONE'] : ['ADICIONAR_TELEFONE'];
}

@Component({
  selector: 'app-schema-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EventoCdcCard],
  templateUrl: './schema-page.html',
  host: { class: 'pagina', 'data-tipo': 'schema' },
})
export class SchemaPage {
  private readonly api = inject(SchemaApi);
  protected readonly ddl = DDL_ACAO;
  protected readonly acoesSchema = acoesSchema;

  protected readonly estado = signal<EstadoSchema | null>(null);
  protected readonly busca = signal<BuscaDdl | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'ALTER TABLE loja.clientes ADD COLUMN telefone text',
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "ALTER TABLE loja.clientes ADD COLUMN telefone text"`,
      descricao: 'O DDL não vai para o fluxo lógico; o próximo DML já traz a coluna nova.',
    },
    {
      endpoint: 'SELECT ... FROM information_schema.columns',
      cli: `psql -c "SELECT column_name, data_type FROM information_schema.columns WHERE table_schema='loja' AND table_name='clientes'"`,
      descricao: 'As colunas atuais da tabela.',
    },
    {
      endpoint: 'Fetch lab.loja.clientes (procurando DDL)',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --from-beginning | grep -i "alter"',
      descricao: 'Nenhum evento de DDL: o pgoutput só envia mudanças de linhas.',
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

  protected alterar(acao: AcaoSchema): Promise<void> {
    return this.executar(async () => {
      this.estado.set((await firstValueFrom(this.api.alterar(acao))).dados);
      this.aviso.set(`${DDL_ACAO[acao]}: agora insira um cliente e veja o evento.`);
    });
  }

  protected inserir(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.inserirCliente());
      await new Promise((resolve) => setTimeout(resolve, 1200));
      this.carregar();
      this.aviso.set(
        'Cliente inserido: compare as colunas da tabela com os campos do último evento.',
      );
    });
  }

  protected buscarDdl(): Promise<void> {
    return this.executar(async () =>
      this.busca.set((await firstValueFrom(this.api.buscarDdl())).dados),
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
