import { Service, inject, signal } from '@angular/core';
import { TerminalStore } from '../terminal/terminal-store';
import { EventoCdc } from './modelos';

/** Estado do EventSource. */
export type EstadoSse = 'desligado' | 'conectando' | 'conectado' | 'reconectando';

const LIMITE_EVENTOS = 300;

/**
 * Fluxo SSE de /v1/eventos/fluxo: um só para a aplicação inteira (todos os tópicos de CDC). Cada evento entra na
 * lista (os mais novos no fim) e no terminal como uma entrada "SSE", com a chamada da entrega. As telas filtram por
 * tópico com {@link eventosDe}.
 */
@Service()
export class FluxoCdc {
  private readonly terminal = inject(TerminalStore);
  private fonte: EventSource | null = null;

  readonly estado = signal<EstadoSse>('desligado');
  readonly eventos = signal<EventoCdc[]>([]);

  /** Abre o SSE (idempotente). */
  conectar(): void {
    if (this.fonte || typeof EventSource === 'undefined') return;
    const fonte = new EventSource('/v1/eventos/fluxo');
    this.fonte = fonte;
    this.estado.set('conectando');
    fonte.onopen = () => this.estado.set('conectado');
    fonte.onerror = () =>
      this.estado.set(fonte.readyState === EventSource.CLOSED ? 'desligado' : 'reconectando');
    fonte.onmessage = (mensagem: MessageEvent<string>) => {
      try {
        this.receber(JSON.parse(mensagem.data) as EventoCdc);
      } catch {
        // linha que não é JSON (comentário de keep-alive): ignora
      }
    };
  }

  /** Trata um evento do SSE (público para os testes). */
  receber(evento: EventoCdc): void {
    this.eventos.update((lista) => [...lista, evento].slice(-LIMITE_EVENTOS));
    if (evento.chamada) {
      this.terminal.registrar({
        metodo: 'SSE',
        url: `${evento.topico} · ${evento.op ? 'op=' + evento.op : evento.formato.toLowerCase()}`,
        status: evento.chamada.status,
        chamadas: [evento.chamada],
        duracaoMs: null,
        erro: null,
      });
    }
  }

  /** Eventos de um tópico, do mais novo para o mais antigo. */
  eventosDe(topico: string, limite = 30): EventoCdc[] {
    return this.eventos()
      .filter((e) => e.topico === topico)
      .slice(-limite)
      .reverse();
  }

  limpar(): void {
    this.eventos.set([]);
  }
}
