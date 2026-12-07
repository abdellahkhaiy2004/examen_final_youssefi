import { Routes } from '@angular/router';

/** One lazily loaded page per business area. */
export const routes: Routes = [
  {
    path: '',
    title: 'E-Bank | Dashboard',
    loadComponent: () => import('./pages/dashboard/dashboard').then((m) => m.Dashboard),
  },
  {
    path: 'beneficiaries',
    title: 'E-Bank | Beneficiaries',
    loadComponent: () =>
      import('./pages/beneficiaries/beneficiaries').then((m) => m.Beneficiaries),
  },
  {
    path: 'transfers',
    title: 'E-Bank | Transfers',
    loadComponent: () => import('./pages/transfers/transfers').then((m) => m.Transfers),
  },
  {
    path: 'assistant',
    title: 'E-Bank | Assistant',
    loadComponent: () => import('./pages/assistant/assistant').then((m) => m.Assistant),
  },
  { path: '**', redirectTo: '' },
];
