import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  Cliente,
  EventoCdc,
  IdentidadeReplica,
  ModoIdentidade,
  Produto,
} from '../../../core/api/modelos';
import { FluxoCdc } from '../../../core/api/fluxo-cdc';
import { mensagemDeErro } from '../../../core/util/erros';
import { valorDe } from '../../../core/util/eventos-dom';
import { EventoCdcCard } from '../../../shared/ui/evento-cdc/evento-cdc';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { EventosApi } from '../eventos-api';

export const TOPICO_CLIENTES = 'lab.loja.clientes';
export const TOPICO_PRODUTOS = 'lab.loja.produtos';
export const EMAIL_VALIDO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export interface FormCliente {
  nome: string;
  email: string;
  cidade: string;
}

/** Problema do formulário de cliente (null = pode enviar). */
export function validarCliente(form: FormCliente): string | null {
  if (!form.nome.trim()) return 'Informe o nome.';
  if (!EMAIL_VALIDO.test(form.email.trim())) return 'Informe um e-mail válido.';
  if (!form.cidade.trim()) return 'Informe a cidade.';
  return null;
}

/** E-mail único para o próximo cliente de exemplo. */
export function emailExemplo(sufixo = Math.random().toString(16).slice(2, 8)): string {
  return `aluno-${sufixo}@exemplo.com.br`;
}

/** Eventos de um ou dos dois tópicos, do mais novo para o mais antigo. */
export function filtrarEventos(
  eventos: readonly EventoCdc[],
  filtro: 'todos' | 'clientes' | 'produtos',
): EventoCdc[] {
  const alvo =
    filtro === 'clientes' ? TOPICO_CLIENTES : filtro === 'produtos' ? TOPICO_PRODUTOS : null;
  return eventos
    .filter((e) => !alvo || e.topico === alvo)
    .slice(-40)
    .reverse();
}

@Component({
  selector: 'app-eventos-page',
  imports: [PaginaCabecalho, TabelaEndpoints, EventoCdcCard],
  templateUrl: './eventos-page.html',
  styles: `
    .eventos {
      display: grid;
      gap: 8px;
      max-height: 70vh;
      overflow-y: auto;
    }
    .identidade {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
    }
    .identidade > div {
      display: grid;
      gap: 6px;
      padding: 10px 12px;
      border: 1px solid var(--linha);
      border-radius: var(--raio);
    }
  `,
  host: { class: 'pagina', 'data-tipo': 'evento' },
})
export class EventosPage {
  private readonly api = inject(EventosApi);
  protected readonly fluxo = inject(FluxoCdc);
  protected readonly valorDe = valorDe;

  protected readonly form = signal<FormCliente>({
    nome: 'Aluno do lab',
    email: emailExemplo(),
    cidade: 'Cuiabá',
  });
  protected readonly problema = computed(() => validarCliente(this.form()));
  protected readonly clientes = signal<Cliente[]>([]);
  protected readonly produtos = signal<Produto[]>([]);
  protected readonly identidade = signal<IdentidadeReplica[]>([]);
  protected readonly filtro = signal<'todos' | 'clientes' | 'produtos'>('todos');
  protected readonly historico = signal<EventoCdc[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly eventos = computed(() => {
    const vistos = new Set<string>();
    const todos = [...this.historico(), ...this.fluxo.eventos()].filter((e) => {
      if (vistos.has(e.id)) return false;
      vistos.add(e.id);
      return true;
    });
    return filtrarEventos(
      todos.filter((e) => e.topico === TOPICO_CLIENTES || e.topico === TOPICO_PRODUTOS),
      this.filtro(),
    );
  });

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'INSERT · UPDATE · DELETE em loja.clientes',
      cli: `docker exec -it debezium-lab-postgres psql -U lab_admin -d loja -c "UPDATE loja.clientes SET cidade='Sinop' WHERE id=3"`,
      descricao: 'DML comum, por JDBC: o Debezium lê a mudança do WAL, sem nenhum gatilho.',
    },
    {
      endpoint: 'Fetch lab.loja.clientes',
      cli: 'docker exec -it debezium-lab-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:19092 --topic lab.loja.clientes --property print.key=true',
      descricao: 'O evento no tópico: a chave é a PK, o valor é o envelope.',
    },
    {
      endpoint: 'ALTER TABLE loja.clientes REPLICA IDENTITY FULL',
      cli: `psql -c "ALTER TABLE loja.clientes REPLICA IDENTITY FULL"`,
      descricao: 'Faz o WAL guardar a linha antiga inteira: o before passa a vir completo.',
    },
    {
      endpoint: 'GET /v1/eventos/fluxo (SSE)',
      cli: 'curl -N http://localhost:29080/v1/eventos/fluxo',
      descricao:
        'O backend lê os tópicos e empurra cada evento para a página por Server-Sent Events.',
    },
  ];

  constructor() {
    this.fluxo.conectar();
    this.carregar();
    for (const topico of [TOPICO_CLIENTES, TOPICO_PRODUTOS]) {
      this.api.recentes(topico, 10).subscribe({
        next: (r) =>
          this.historico.update((h) =>
            [...h, ...r.dados].sort((a, b) => a.timestamp.localeCompare(b.timestamp)),
          ),
        error: () => undefined,
      });
    }
  }

  protected carregar(): void {
    this.api.clientes().subscribe({
      next: (r) => this.clientes.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
    this.api
      .produtos()
      .subscribe({ next: (r) => this.produtos.set(r.dados.slice(0, 8)), error: () => undefined });
    this.api
      .identidade()
      .subscribe({ next: (r) => this.identidade.set(r.dados), error: () => undefined });
  }

  protected alterar(campo: keyof FormCliente, valor: string): void {
    this.form.update((f) => ({ ...f, [campo]: valor }));
  }

  protected inserir(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.inserirCliente(this.form()));
      this.form.update((f) => ({ ...f, email: emailExemplo() }));
      this.aviso.set(`Cliente ${r.dados.id} inserido: o evento op=c chega em seguida.`);
    });
  }

  protected mudarCidade(cliente: Cliente): Promise<void> {
    const cidade = cliente.cidade === 'Sinop' ? 'Rondonópolis' : 'Sinop';
    return this.executar(async () => {
      await firstValueFrom(
        this.api.alterarCliente(cliente.id, { nome: cliente.nome, email: cliente.email, cidade }),
      );
      this.aviso.set(`UPDATE no cliente ${cliente.id}: cidade ${cliente.cidade} → ${cidade}.`);
    });
  }

  protected remover(cliente: Cliente): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.removerCliente(cliente.id));
      this.aviso.set(`DELETE no cliente ${cliente.id}: chegam o evento op=d e o tombstone.`);
    });
  }

  protected mudarEstoque(produto: Produto): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(
        this.api.alterarProduto(produto.id, {
          nome: produto.nome,
          preco: produto.preco,
          estoque: produto.estoque + 1,
        }),
      );
      this.aviso.set(
        `UPDATE no produto ${produto.id}: estoque ${produto.estoque} → ${produto.estoque + 1}.`,
      );
    });
  }

  protected trocarIdentidade(item: IdentidadeReplica): Promise<void> {
    const modo: ModoIdentidade = item.modo === 'FULL' ? 'DEFAULT' : 'FULL';
    return this.executar(async () => {
      await firstValueFrom(this.api.alterarIdentidade(item.tabela, modo));
      this.aviso.set(
        `loja.${item.tabela} agora usa REPLICA IDENTITY ${modo}: faça um UPDATE e compare o before.`,
      );
    });
  }

  private async executar(acao: () => Promise<unknown>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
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
