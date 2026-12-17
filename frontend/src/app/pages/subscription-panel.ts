import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { SubscriptionApi, URLS } from '../core/api.service';
import { errorMessage, euros, longDate, shortDate } from '../core/format';
import { MySubscription } from '../core/models';

/**
 * Η καρτέλα «Συνδρομή» των ρυθμίσεων λογαριασμού: κατάσταση, πληρωμή ενός μήνα με κάρτα και ιστορικό.
 * Η κάρτα συμπληρώνεται στη σελίδα της Viva Wallet: στο app δεν περνάει ποτέ.
 */
@Component({
  selector: 'app-subscription-panel',
  template: `
    @if (sub.error()) {
      <p class="error-box" role="alert">Δεν φορτώθηκε η συνδρομή σου. Δοκίμασε ξανά.</p>
    } @else if (!sub.hasValue()) {
      <div class="skeleton"></div>
    } @else {
      @let s = sub.value();
      <section class="card block" aria-labelledby="h-sub">
        <div class="block-head">
          <h2 id="h-sub">Συνδρομή μέλους</h2>
          <p class="muted small">Μηνιαία συνδρομή {{ euros(s.monthlyAmountCents) }}. Στηρίζει τα έξοδα της ομάδας.</p>
        </div>

        <div class="status" [class]="'status ' + state()">
          <span class="dot" aria-hidden="true"></span>
          <div>
            @switch (state()) {
              @case ('active') {
                <strong>Ενεργή</strong>
                <span class="small">έως {{ longDate(s.paidUntil!) }}</span>
              }
              @case ('expired') {
                <strong>Έληξε</strong>
                <span class="small">στις {{ longDate(s.paidUntil!) }}</span>
              }
              @default {
                <strong>Χωρίς συνδρομή</strong>
                <span class="small">Δεν έχεις πληρώσει ακόμα.</span>
              }
            }
          </div>
        </div>

        @if (s.cardPayments) {
          @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
          <div class="actions">
            <button class="btn btn-primary" type="button" (click)="pay()" [disabled]="busy()">
              {{ busy() ? 'Μεταφορά στην πληρωμή…' : (s.active ? 'Ανανέωση για 1 μήνα' : 'Πληρωμή 1 μήνα') + ' · ' + euros(s.monthlyAmountCents) }}
            </button>
          </div>
          <p class="muted small">
            Η πληρωμή γίνεται με ασφάλεια στη σελίδα της Viva Wallet (κάρτα, Apple Pay, Google Pay).
            @if (s.active) { Ο νέος μήνας προστίθεται μετά τη λήξη της τρέχουσας συνδρομής, οπότε δεν χάνεις μέρες. }
          </p>
        } @else {
          <p class="notice small">Η πληρωμή με κάρτα δεν είναι διαθέσιμη ακόμα. Μπορείς να πληρώσεις τη συνδρομή στον σύλλογο.</p>
        }
      </section>

      <section class="card block" aria-labelledby="h-history">
        <div class="block-head">
          <h2 id="h-history">Ιστορικό πληρωμών</h2>
        </div>
        <ul class="history">
          @for (p of s.payments; track p.id) {
            <li>
              <div class="info">
                <strong>{{ euros(p.amountCents) }}</strong>
                <span class="muted small">
                  {{ shortDate(p.paidAt) }} · {{ p.method === 'VIVA' ? 'Κάρτα' : 'Στον σύλλογο' }}
                  · {{ p.months === 1 ? '1 μήνας' : p.months + ' μήνες' }}
                </span>
              </div>
              <span class="muted small period">{{ longDate(p.periodStart) }} – {{ longDate(p.periodEnd) }}</span>
            </li>
          } @empty {
            <li class="muted small">Δεν υπάρχουν πληρωμές ακόμα.</li>
          }
        </ul>
      </section>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 16px; }
    .block { display: flex; flex-direction: column; gap: 16px; padding: 22px 24px; }
    .block-head { display: flex; flex-direction: column; gap: 4px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
    h2 { font-size: 18px; font-weight: 800; }
    .actions { display: flex; justify-content: flex-start; }
    .notice { background: var(--accent-soft); border-radius: 12px; padding: 14px; }

    .status { display: flex; align-items: center; gap: 12px; border-radius: 12px; padding: 14px 16px; background: var(--bg); }
    .status div { display: flex; flex-direction: column; gap: 2px; }
    .status strong { font-size: 16px; }
    .dot { width: 12px; height: 12px; border-radius: 50%; flex-shrink: 0; background: var(--muted); }
    .status.active { background: var(--win-bg); color: var(--win-fg); }
    .status.active .dot { background: var(--win-fg); }
    .status.expired { background: var(--loss-bg); color: var(--loss-fg); }
    .status.expired .dot { background: var(--loss-fg); }

    .history { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; }
    .history li { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 0; border-bottom: 1px solid var(--line); flex-wrap: wrap; }
    .history li:last-child { border-bottom: 0; }
    .history .info { display: flex; flex-direction: column; gap: 2px; }

    @media (max-width: 767px) {
      .block { padding: 18px 16px; }
      .actions > .btn { flex: 1; }
    }
  `,
})
export class SubscriptionPanel {
  private readonly api = inject(SubscriptionApi);

  protected readonly sub = httpResource<MySubscription>(() => URLS.mySubscription);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly euros = euros;
  protected readonly longDate = longDate;
  protected readonly shortDate = shortDate;

  protected readonly state = computed<'active' | 'expired' | 'none'>(() => {
    const s = this.sub.hasValue() ? this.sub.value() : null;
    if (!s?.paidUntil) return 'none';
    return s.active ? 'active' : 'expired';
  });

  /** Ο browser φεύγει για τη Viva· γυρίζει στο /payment/success ή /payment/failure. */
  protected pay(): void {
    this.busy.set(true);
    this.error.set('');
    this.api.checkout().subscribe({
      next: (r) => window.location.assign(r.checkoutUrl),
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
