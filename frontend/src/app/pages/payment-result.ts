import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { SubscriptionApi } from '../core/api.service';
import { errorMessage, longDate } from '../core/format';

type State = 'checking' | 'paid' | 'failed' | 'cancelled';

/**
 * Εδώ γυρίζει η Viva Wallet μετά την πληρωμή: /payment/success?t=<transactionId>&s=<orderCode>
 * ή /payment/failure. Η επιτυχία ελέγχεται πάντα από το backend με τη Viva (όχι από το URL).
 * Αν ο χρήστης κλείσει τη σελίδα, την πληρωμή την ολοκληρώνει το webhook.
 */
@Component({
  selector: 'app-payment-result',
  imports: [RouterLink],
  template: `
    <header class="page-header"><h1>Πληρωμή συνδρομής</h1></header>
    <main class="page-body">
      <section class="card box" aria-live="polite">
        @switch (state()) {
          @case ('checking') {
            <div class="icon wait" aria-hidden="true"></div>
            <h2>Έλεγχος πληρωμής…</h2>
            <p class="muted">Μην κλείσεις τη σελίδα.</p>
          }
          @case ('paid') {
            <div class="icon ok" aria-hidden="true">✓</div>
            <h2>Η πληρωμή ολοκληρώθηκε</h2>
            <p class="muted">Η συνδρομή σου είναι ενεργή έως <strong>{{ until() }}</strong>. Ευχαριστούμε!</p>
          }
          @case ('failed') {
            <div class="icon bad" aria-hidden="true">!</div>
            <h2>Δεν επιβεβαιώθηκε η πληρωμή</h2>
            <p class="muted">{{ message() }}</p>
            <p class="muted small">Αν χρεώθηκε η κάρτα σου, η συνδρομή θα ενημερωθεί σε λίγα λεπτά.</p>
          }
          @default {
            <div class="icon bad" aria-hidden="true">✕</div>
            <h2>Η πληρωμή δεν έγινε</h2>
            <p class="muted">Δεν χρεώθηκε τίποτα. Μπορείς να δοκιμάσεις ξανά.</p>
          }
        }
        @if (state() !== 'checking') {
          <a class="btn btn-primary" routerLink="/account" [queryParams]="{ tab: 'subscription' }">Στη συνδρομή μου</a>
        }
      </section>
    </main>
  `,
  styles: `
    .box { display: flex; flex-direction: column; align-items: center; gap: 12px; text-align: center; padding: 32px 20px; max-width: 520px; margin: 0 auto; }
    h2 { font-size: 20px; font-weight: 800; }
    .icon {
      width: 56px; height: 56px; border-radius: 50%;
      display: flex; align-items: center; justify-content: center; font-size: 28px; font-weight: 800;
    }
    .icon.ok { background: var(--win-bg); color: var(--win-fg); }
    .icon.bad { background: var(--loss-bg); color: var(--loss-fg); }
    .icon.wait { border: 4px solid var(--line); border-top-color: var(--brand); animation: spin 0.9s linear infinite; }
    @keyframes spin { to { transform: rotate(360deg); } }
    .btn { margin-top: 8px; }
  `,
})
export class PaymentResult {
  private readonly api = inject(SubscriptionApi);
  private readonly route = inject(ActivatedRoute);

  protected readonly state = signal<State>('checking');
  protected readonly until = signal('');
  protected readonly message = signal('');

  constructor() {
    const result = this.route.snapshot.paramMap.get('result');
    const transactionId = this.route.snapshot.queryParamMap.get('t');
    if (result !== 'success' || !transactionId) {
      this.state.set('cancelled');
      return;
    }
    this.api.confirm(transactionId).subscribe({
      next: (s) => {
        this.until.set(s.paidUntil ? longDate(s.paidUntil) : '');
        this.state.set('paid');
      },
      error: (e) => {
        this.message.set(errorMessage(e));
        this.state.set('failed');
      },
    });
  }
}
