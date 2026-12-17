import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, euros, longDate, shortDate } from '../core/format';
import { MemberSubscription, SubscriptionOverview } from '../core/models';

type Filter = 'all' | 'active' | 'expired' | 'never';

const FILTERS: { key: Filter; label: string }[] = [
  { key: 'all', label: 'Όλοι' },
  { key: 'active', label: 'Ενεργοί' },
  { key: 'expired', label: 'Έληξαν' },
  { key: 'never', label: 'Ποτέ' },
];

/** Συνδρομές: ποιος έχει πληρώσει, μηνιαίο ποσό, καταχώρηση πληρωμής με μετρητά, πρόσφατες πληρωμές. */
@Component({
  selector: 'app-admin-subscriptions',
  imports: [ReactiveFormsModule],
  template: `
    @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
    @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }

    <!-- Μηνιαίο ποσό -->
    <form class="card form" [formGroup]="amount" (ngSubmit)="saveAmount()">
      <h2>Μηνιαία συνδρομή</h2>
      <div class="field">
        <label for="amount">Ποσό (€)</label>
        <input id="amount" class="input" type="number" inputmode="decimal" min="1" max="1000" step="0.5" formControlName="euros" />
        <span class="muted small">Ισχύει για τις επόμενες πληρωμές· όσες έχουν γίνει δεν αλλάζουν.</span>
      </div>
      <p class="muted small">
        Πληρωμή με κάρτα (Viva Wallet):
        <strong>{{ data.hasValue() ? (data.value().cardPayments ? 'ενεργή' : 'ανενεργή (λείπουν τα κλειδιά της Viva στο .env)') : '…' }}</strong>
      </p>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="amount.invalid || busy() || !amountChanged()">Αποθήκευση ποσού</button>
      </div>
    </form>

    <!-- Μέλη -->
    <h2>Μέλη{{ data.hasValue() ? ' · ' + counts().active + ' ενεργά από ' + data.value().members.length : '' }}</h2>
    <div class="segmented" role="group" aria-label="Φίλτρο μελών">
      @for (f of filters; track f.key) {
        <button type="button" [class.active]="filter() === f.key" [attr.aria-pressed]="filter() === f.key" (click)="filter.set(f.key)">
          {{ f.label }} ({{ counts()[f.key] }})
        </button>
      }
    </div>
    <div class="list">
      @for (m of visible(); track m.userId) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ m.fullName }}</span>
            <span class="muted small">{{ m.email }}</span>
            <span class="small">
              @if (m.active) {
                <span class="badge badge-WIN">ΕΝΕΡΓΗ</span> έως {{ longDate(m.paidUntil!) }}
              } @else if (m.paidUntil) {
                <span class="badge badge-LOSS">ΕΛΗΞΕ</span> στις {{ longDate(m.paidUntil) }}
              } @else {
                <span class="badge badge-muted">ΧΩΡΙΣ ΣΥΝΔΡΟΜΗ</span>
              }
            </span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="openManual(m)" [disabled]="busy()">Μετρητά</button>
          </div>
          @if (manualFor()?.userId === m.userId) {
            <form class="manual" [formGroup]="manual" (ngSubmit)="saveManual(m)">
              <div class="field">
                <label for="months">Μήνες</label>
                <select id="months" class="input" formControlName="months">
                  @for (n of monthOptions; track n) { <option [ngValue]="n">{{ n }} · {{ euros(n * monthlyCents()) }}</option> }
                </select>
              </div>
              <div class="field">
                <label for="note">Σημείωση (προαιρετικά)</label>
                <input id="note" class="input" formControlName="note" maxlength="200" placeholder="π.χ. μετρητά στην προπόνηση" />
              </div>
              <div class="form-actions">
                <button class="btn btn-primary" type="submit" [disabled]="manual.invalid || busy()">Καταχώρηση</button>
                <button class="btn btn-ghost" type="button" (click)="manualFor.set(null)">Άκυρο</button>
              </div>
            </form>
          }
        </div>
      } @empty {
        <p class="empty">{{ data.hasValue() ? 'Κανένα μέλος σε αυτή την κατηγορία.' : 'Φόρτωση…' }}</p>
      }
    </div>

    <!-- Πρόσφατες πληρωμές -->
    <h2>Πρόσφατες πληρωμές</h2>
    <div class="list">
      @for (p of data.value()?.payments ?? []; track p.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ p.userName }} · {{ euros(p.amountCents) }}</span>
            <span class="muted small">
              {{ shortDate(p.paidAt) }} · {{ p.method === 'VIVA' ? 'Κάρτα (Viva)' : 'Μετρητά / έμβασμα' }}
              · {{ longDate(p.periodStart) }} – {{ longDate(p.periodEnd) }}
            </span>
            @if (p.note) { <span class="muted small">{{ p.note }}</span> }
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν πληρωμές ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .list-row { flex-wrap: wrap; }
    .manual { flex-basis: 100%; display: flex; flex-direction: column; gap: 10px; padding-top: 10px; border-top: 1px solid var(--line); }
    .segmented { overflow-x: auto; }
    .segmented button { flex-shrink: 0; padding: 0 10px; }
  `,
})
export class AdminSubscriptions {
  private readonly api = inject(AdminApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly data = httpResource<SubscriptionOverview>(() => URLS.adminSubscriptions);
  protected readonly filter = signal<Filter>('all');
  protected readonly manualFor = signal<MemberSubscription | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly filters = FILTERS;
  protected readonly monthOptions = Array.from({ length: 12 }, (_, i) => i + 1);
  protected readonly euros = euros;
  protected readonly longDate = longDate;
  protected readonly shortDate = shortDate;

  protected readonly amount = this.fb.group({
    euros: [10, [Validators.required, Validators.min(1), Validators.max(1000)]],
  });
  protected readonly manual = this.fb.group({
    months: [1, [Validators.required, Validators.min(1), Validators.max(12)]],
    note: ['', Validators.maxLength(200)],
  });

  protected readonly monthlyCents = computed(() => (this.data.hasValue() ? this.data.value().monthlyAmountCents : 0));

  protected readonly counts = computed(() => {
    const members = this.data.hasValue() ? this.data.value().members : [];
    return {
      all: members.length,
      active: members.filter((m) => m.active).length,
      expired: members.filter((m) => !m.active && m.paidUntil).length,
      never: members.filter((m) => !m.paidUntil).length,
    };
  });

  protected readonly visible = computed(() => {
    const members = this.data.hasValue() ? this.data.value().members : [];
    switch (this.filter()) {
      case 'active': return members.filter((m) => m.active);
      case 'expired': return members.filter((m) => !m.active && m.paidUntil);
      case 'never': return members.filter((m) => !m.paidUntil);
      default: return members;
    }
  });

  private readonly typedEuros = toSignal(this.amount.controls.euros.valueChanges, { initialValue: 10 });
  protected readonly amountChanged = computed(() => Math.round(this.typedEuros() * 100) !== this.monthlyCents());

  constructor() {
    // Η φόρμα παίρνει το αποθηκευμένο ποσό μόλις φορτωθεί (και μετά από κάθε αλλαγή).
    effect(() => {
      const cents = this.monthlyCents();
      if (cents) this.amount.reset({ euros: cents / 100 });
    });
  }

  protected saveAmount(): void {
    if (this.amount.invalid) return;
    const cents = Math.round(this.amount.getRawValue().euros * 100);
    this.run(this.api.setSubscriptionAmount(cents), `Η μηνιαία συνδρομή έγινε ${euros(cents)}.`);
  }

  protected openManual(m: MemberSubscription): void {
    this.manual.reset({ months: 1, note: '' });
    this.manualFor.set(m);
  }

  protected saveManual(m: MemberSubscription): void {
    const { months, note } = this.manual.getRawValue();
    const total = euros(months * this.monthlyCents());
    if (!confirm(`Καταχώρηση πληρωμής ${total} (${months} ${months === 1 ? 'μήνας' : 'μήνες'}) για ${m.fullName};`)) return;
    this.run(this.api.addManualPayment(m.userId, months, note.trim()), `Καταχωρήθηκε πληρωμή ${total} για ${m.fullName}.`, () =>
      this.manualFor.set(null),
    );
  }

  private run(call: ReturnType<AdminApi['setSubscriptionAmount']>, success: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: (overview) => {
        this.busy.set(false);
        this.data.set(overview);
        this.done.set(success);
        after?.();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
