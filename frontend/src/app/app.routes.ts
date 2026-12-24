import { Routes } from '@angular/router';
import { adminGuard, authDialogGuard, authGuard } from './core/guards';

export const routes: Routes = [
  // Σύνδεση και εγγραφή: παράθυρο πάνω από τη σελίδα, όχι σελίδες. Οι παλιοί σύνδεσμοι ανοίγουν την αρχική με το παράθυρο.
  { path: 'login', canActivate: [authDialogGuard('login')], children: [] },
  { path: 'register', canActivate: [authDialogGuard('register')], children: [] },

  // Δημόσιο site, με το κάτω μενού: ανοιχτό σε όλους· μόνο λογαριασμός και πληρωμή θέλουν σύνδεση
  {
    path: '',
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', title: 'Αρχική', loadComponent: () => import('./pages/home').then((m) => m.Home) },
      { path: 'news', title: 'Ανακοινώσεις', loadComponent: () => import('./pages/news').then((m) => m.News) },
      { path: 'matches', title: 'Αγώνες', loadComponent: () => import('./pages/matches').then((m) => m.Matches) },
      { path: 'matches/:id', title: 'Αγώνας', loadComponent: () => import('./pages/match-detail').then((m) => m.MatchDetail) },
      { path: 'standings', title: 'Βαθμολογία', loadComponent: () => import('./pages/standings').then((m) => m.Standings) },
      { path: 'account', canActivate: [authGuard], title: 'Ρυθμίσεις λογαριασμού', loadComponent: () => import('./pages/account').then((m) => m.Account) },
      // Επιστροφή από τη Viva Wallet: /payment/success?t=… ή /payment/failure
      { path: 'payment/:result', canActivate: [authGuard], title: 'Πληρωμή συνδρομής', loadComponent: () => import('./pages/payment-result').then((m) => m.PaymentResult) },
      { path: 'academy', title: 'Ακαδημία', loadComponent: () => import('./pages/academy').then((m) => m.Academy) },
      { path: 'about', title: 'Σύλλογος', loadComponent: () => import('./pages/about').then((m) => m.About) },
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
      { path: 'rewards', title: 'Admin · Επιβραβεύσεις', loadComponent: () => import('./admin/admin-rewards').then((m) => m.AdminRewards) },
      { path: 'academy', title: 'Admin · Ακαδημία', loadComponent: () => import('./admin/admin-academy').then((m) => m.AdminAcademy) },
      { path: 'about', title: 'Admin · Σύλλογος', loadComponent: () => import('./admin/admin-about').then((m) => m.AdminAbout) },
      { path: 'announcements', title: 'Admin · Ανακοινώσεις', loadComponent: () => import('./admin/admin-announcements').then((m) => m.AdminAnnouncements) },
      { path: 'matches', title: 'Admin · Προσθήκη αγώνα', loadComponent: () => import('./admin/admin-matches').then((m) => m.AdminMatches) },
      { path: 'teams', title: 'Admin · Ομάδες', loadComponent: () => import('./admin/admin-teams').then((m) => m.AdminTeams) },
      { path: 'players', title: 'Admin · Ρόστερ & επιτελείο', loadComponent: () => import('./admin/admin-players').then((m) => m.AdminPlayers) },
      // Το επιτελείο είναι πλέον μέσα στο «Ρόστερ».
      { path: 'staff', redirectTo: 'players' },
      { path: 'users', title: 'Admin · Χρήστες', loadComponent: () => import('./admin/admin-users').then((m) => m.AdminUsers) },
      { path: 'subscriptions', title: 'Admin · Συνδρομές', loadComponent: () => import('./admin/admin-subscriptions').then((m) => m.AdminSubscriptions) },
    ],
  },

  { path: '**', redirectTo: '' },
];
