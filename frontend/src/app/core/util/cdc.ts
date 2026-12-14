import { EstadoConector, EventoCdc, Op } from '../api/modelos';

export const ROTULO_OP: Record<Op, string> = {
  c: 'c · create',
  u: 'u · update',
  d: 'd · delete',
  r: 'r · read (snapshot)',
  t: 't · truncate',
  m: 'm · message',
};

/** Classe do badge para cada op: criação verde, remoção vermelha, snapshot âmbar. */
export function classeOp(op: Op | null | undefined): string {
  if (op === 'c') return 'badge badge--ok';
  if (op === 'd') return 'badge badge--perigo';
  if (op === 'r') return 'badge badge--alerta';
  return 'badge badge--tipo';
}

/** Classe do badge para o estado de um conector. */
export function classeEstadoConector(estado: EstadoConector | null | undefined): string {
  if (estado === 'RUNNING') return 'badge badge--ok';
  if (estado === 'FAILED') return 'badge badge--perigo';
  if (estado === 'PAUSED' || estado === 'STOPPED' || estado === 'RESTARTING')
    return 'badge badge--alerta';
  return 'badge';
}

export interface LinhaDiff {
  campo: string;
  antes: string;
  depois: string;
  mudou: boolean;
}

function texto(valor: unknown): string {
  if (valor === undefined) return '—';
  if (valor === null) return 'null';
  return typeof valor === 'object' ? JSON.stringify(valor) : String(valor);
}

/** Campos do before e do after lado a lado, marcando os que mudaram (só os do after num insert). */
export function diffEvento(evento: Pick<EventoCdc, 'before' | 'after'>): LinhaDiff[] {
  const campos = new Set<string>([
    ...Object.keys(evento.before ?? {}),
    ...Object.keys(evento.after ?? {}),
  ]);
  return [...campos].map((campo) => {
    const antes = evento.before ? texto(evento.before[campo]) : '—';
    const depois = evento.after ? texto(evento.after[campo]) : '—';
    return { campo, antes, depois, mudou: !!evento.before && !!evento.after && antes !== depois };
  });
}

/** A chave do evento em texto: {"id":7} → "id=7". */
export function textoChave(chave: unknown): string {
  if (chave === null || chave === undefined) return '(sem chave)';
  if (typeof chave === 'object') {
    return Object.entries(chave as Record<string, unknown>)
      .map(([k, v]) => `${k}=${texto(v)}`)
      .join(', ');
  }
  return String(chave);
}

/** "0/1C14DD8" ↔ número: o LSN é um deslocamento de 64 bits no WAL, escrito como alto/baixo em hexa. */
export function lsnParaNumero(lsn: string | null | undefined): number | null {
  if (!lsn || !lsn.includes('/')) return null;
  const [alto, baixo] = lsn.split('/');
  const a = Number.parseInt(alto, 16);
  const b = Number.parseInt(baixo, 16);
  if (Number.isNaN(a) || Number.isNaN(b)) return null;
  return a * 2 ** 32 + b;
}

/** Bytes de WAL entre dois LSNs (null se algum faltar). */
export function distanciaLsn(
  de: string | null | undefined,
  ate: string | null | undefined,
): number | null {
  const a = lsnParaNumero(de);
  const b = lsnParaNumero(ate);
  return a === null || b === null ? null : b - a;
}
