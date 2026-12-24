import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { RewardsStatus } from '../core/rewards-status.service';
import { UserMenu } from '../shared/user-menu';

@Component({
  selector: 'app-admin-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UserMenu],
  template: `
    <!-- Κινητό: μπάρα και καρτέλες μαζί, κολλημένα πάνω. Υπολογιστής: οι καρτέλες γίνονται κάθετο μενού αριστερά. -->
    <div class="top">
      <header class="admin-header">
        <div class="title-row">
          <a class="back" routerLink="/" aria-label="Πίσω στο app">
            <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M15 18l-6-6 6-6" /></svg>
          </a>
          <div>
            <p class="tag">ADMIN</p>
            <h1>Διαχείριση</h1>
          </div>
          <app-user-menu class="user" />
        </div>
      </header>
      <nav class="tabs" aria-label="Ενότητες διαχείρισης">
        @for (t of tabs; track t.path) {
          <a [routerLink]="t.path" routerLinkActive="active" ariaCurrentWhenActive="page">
            {{ t.label }}
            <!-- Αιτήματα εξαργύρωσης που περιμένουν -->
            @if (t.path === 'rewards' && rewards.pendingCount(); as n) {
              <span class="count" aria-hidden="true">{{ n }}</span>
              <span class="sr-only">({{ n }} {{ n === 1 ? 'αίτημα περιμένει' : 'αιτήματα περιμένουν' }})</span>
            }
          </a>
        }
      </nav>
    </div>
    <main class="admin-body">
      <router-outlet />
    </main>
  `,
  styleUrl: './admin.scss',
})
export class AdminShell {
  protected readonly rewards = inject(RewardsStatus);
  protected readonly tabs = [
    { path: 'results', label: 'Αποτελέσματα' },
    { path: 'announcements', label: 'Ανακοινώσεις' },
    { path: 'matches', label: 'Προσθήκη αγώνα' },
    { path: 'teams', label: 'Ομάδες' },
    { path: 'players', label: 'Ρόστερ & επιτελείο' },
    { path: 'users', label: 'Χρήστες' },
    { path: 'subscriptions', label: 'Συνδρομές' },
    { path: 'rewards', label: 'Επιβραβεύσεις' },
    { path: 'academy', label: 'Ακαδημία' },
    { path: 'about', label: 'Σύλλογος' },
  ];
}
