import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard } from './core/guards';

export const routes: Routes = [
  // Σύνδεση και εγγραφή (χωρίς κάτω μενού)
  { path: 'login', canActivate: [guestGuard], title: 'Σύνδεση', loadComponent: () => import('./pages/login').then((m) => m.Login) },
  { path: 'register', canActivate: [guestGuard], title: 'Εγγραφή', loadComponent: () => import('./pages/register').then((m) => m.Register) },
  // Ανοιχτές και σε συνδεδεμένους (π.χ. από τις ρυθμίσεις λογαριασμού ή από τον σύνδεσμο του email)
  { path: 'forgot-password', title: 'Ξέχασα τον κωδικό', loadComponent: () => import('./pages/forgot-password').then((m) => m.ForgotPassword) },
  { path: 'reset-password', title: 'Νέος κωδικός', loadComponent: () => import('./pages/reset-password').then((m) => m.ResetPassword) },

  // Οι οθόνες του χρήστη, με το κάτω μενού
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', title: 'Αρχική', loadComponent: () => import('./pages/home').then((m) => m.Home) },
      { path: 'news', title: 'Ανακοινώσεις', loadComponent: () => import('./pages/news').then((m) => m.News) },
      { path: 'matches', title: 'Αγώνες', loadComponent: () => import('./pages/matches').then((m) => m.Matches) },
      { path: 'matches/:id', title: 'Αγώνας', loadComponent: () => import('./pages/match-detail').then((m) => m.MatchDetail) },
      { path: 'standings', title: 'Βαθμολογία', loadComponent: () => import('./pages/standings').then((m) => m.Standings) },
      { path: 'account', title: 'Ρυθμίσεις λογαριασμού', loadComponent: () => import('./pages/account').then((m) => m.Account) },
      { path: 'about', title: 'Η Ομάδα', loadComponent: () => import('./pages/about').then((m) => m.About) },
      { path: 'roster', title: 'Ρόστερ', loadComponent: () => import('./pages/roster').then((m) => m.Roster) },
      { path: 'roster/:id', title: 'Παίκτης', loadComponent: () => import('./pages/player').then((m) => m.PlayerPage) },
    ],
  },

  // Διαχείριση (μόνο admin)
  {
    path: 'admin',
    canActivate: [authGuard, adminGuard],
    loadComponent: () => import('./admin/admin-shell').then((m) => m.AdminShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'results' },
      { path: 'results', title: 'Admin · Αποτελέσματα', loadComponent: () => import('./admin/admin-results').then((m) => m.AdminResults) },
      // Οι λεπτομέρειες αγώνα είναι πλέον μέσα στα «Αποτελέσματα» (κρατάει το ?match=).
      { path: 'details', redirectTo: 'results' },
      { path: 'about', title: 'Admin · Η Ομάδα', loadComponent: () => import('./admin/admin-about').then((m) => m.AdminAbout) },
      { path: 'announcements', title: 'Admin · Ανακοινώσεις', loadComponent: () => import('./admin/admin-announcements').then((m) => m.AdminAnnouncements) },
      { path: 'matches', title: 'Admin · Προσθήκη αγώνα', loadComponent: () => import('./admin/admin-matches').then((m) => m.AdminMatches) },
      { path: 'teams', title: 'Admin · Ομάδες', loadComponent: () => import('./admin/admin-teams').then((m) => m.AdminTeams) },
      { path: 'players', title: 'Admin · Ρόστερ', loadComponent: () => import('./admin/admin-players').then((m) => m.AdminPlayers) },
      { path: 'staff', title: 'Admin · Επιτελείο', loadComponent: () => import('./admin/admin-staff').then((m) => m.AdminStaff) },
      { path: 'users', title: 'Admin · Χρήστες', loadComponent: () => import('./admin/admin-users').then((m) => m.AdminUsers) },
    ],
  },

  { path: '**', redirectTo: '' },
];
