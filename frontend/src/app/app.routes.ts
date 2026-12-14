import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    title: 'Debezium Lab',
    loadComponent: () =>
      import('./features/inicio/inicio-page/inicio-page').then((m) => m.InicioPage),
  },
  {
    path: 'wal',
    title: 'Decodificação lógica · Debezium Lab',
    loadComponent: () => import('./features/wal/wal-page/wal-page').then((m) => m.WalPage),
  },
  {
    path: 'conector',
    title: 'Conector Postgres · Debezium Lab',
    loadComponent: () =>
      import('./features/conector/conector-page/conector-page').then((m) => m.ConectorPage),
  },
  {
    path: 'eventos',
    title: 'Eventos de mudança · Debezium Lab',
    loadComponent: () =>
      import('./features/eventos/eventos-page/eventos-page').then((m) => m.EventosPage),
  },
  {
    path: 'snapshot',
    title: 'Snapshot · Debezium Lab',
    loadComponent: () =>
      import('./features/snapshot/snapshot-page/snapshot-page').then((m) => m.SnapshotPage),
  },
  {
    path: 'transformacoes',
    title: 'Transformações (SMT) · Debezium Lab',
    loadComponent: () =>
      import('./features/transformacoes/transformacoes-page/transformacoes-page').then(
        (m) => m.TransformacoesPage,
      ),
  },
  {
    path: 'outbox',
    title: 'Outbox · Debezium Lab',
    loadComponent: () =>
      import('./features/outbox/outbox-page/outbox-page').then((m) => m.OutboxPage),
  },
  {
    path: 'schema',
    title: 'Mudanças de schema · Debezium Lab',
    loadComponent: () =>
      import('./features/schema/schema-page/schema-page').then((m) => m.SchemaPage),
  },
  {
    path: 'server',
    title: 'Debezium Server · Debezium Lab',
    loadComponent: () =>
      import('./features/server/server-page/server-page').then((m) => m.ServerPage),
  },
  {
    path: 'falhas',
    title: 'Falhas e recuperação · Debezium Lab',
    loadComponent: () =>
      import('./features/falhas/falhas-page/falhas-page').then((m) => m.FalhasPage),
  },
  {
    path: 'console',
    title: 'Console · Debezium Lab',
    loadComponent: () =>
      import('./features/console/console-page/console-page').then((m) => m.ConsolePage),
  },
  { path: '**', redirectTo: '' },
];
