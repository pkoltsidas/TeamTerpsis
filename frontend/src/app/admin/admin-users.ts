import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, shortDate } from '../core/format';
import { User } from '../core/models';

@Component({
  selector: 'app-admin-users',
  template: `
    <h2>Χρήστες{{ users.hasValue() ? ' · ' + users.value().length : '' }}</h2>
    <p class="muted small">Η εγγραφή είναι ανοιχτή. Εδώ βλέπεις ποιοι έχουν μπει και μπορείς να αφαιρέσεις κάποιον.</p>
    @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
    <div class="list">
      @for (u of users.value() ?? []; track u.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ u.fullName }}@if (u.role === 'ADMIN') { <span class="badge badge-accent" style="margin-left: 6px">ADMIN</span> }</span>
            <span class="muted small">{{ u.email }} · από {{ shortDate(u.createdAt) }}</span>
          </div>
          @if (u.role !== 'ADMIN') {
            <div class="row-actions">
              <button class="btn btn-small btn-danger" type="button" (click)="remove(u)" [disabled]="busy()">Αφαίρεση</button>
            </div>
          }
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν χρήστες ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
})
export class AdminUsers {
  private readonly api = inject(AdminApi);

  protected readonly users = httpResource<User[]>(() => URLS.adminUsers);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly shortDate = shortDate;

  protected remove(u: User): void {
    if (!confirm(`Αφαίρεση του ${u.fullName} (${u.email}); Θα χάσει αμέσως την πρόσβαση.`)) return;
    this.busy.set(true);
    this.error.set('');
    this.api.deleteUser(u.id).subscribe({
      next: () => {
        this.busy.set(false);
        this.users.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
