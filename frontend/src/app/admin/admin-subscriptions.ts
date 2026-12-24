import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, euros, longDate, normalizeName, shortDate } from '../core/format';
import { MemberSubscription, PaymentAuditEntry, SubscriptionOverview, SubscriptionPayment } from '../core/models';

type Filter = 'all' | 'active' | 'expired' | 'never';

const FILTERS: { key: Filter; label: string }[] = [
  { key: 'all', label: 'Όλοι' },
  { key: 'active', label: 'Ενεργοί' },
  { key: 'expired', label: 'Έληξαν' },
  { key: 'never', label: 'Ποτέ' },
];

/** Συνδρομές: ποιος έχει πληρώσει, μηνιαίο ποσό, καταχώρηση πληρωμής με μετρητά, πρόσφατες πληρωμές και ακύρωσή τους. */
@Component({
  selector: 'app-admin-subscriptions',
  imports: [ReactiveFormsModule, FormsModule],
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
    <input class="input search" type="search" [ngModel]="search()" (ngModelChange)="search.set($event)"
           placeholder="Αναζήτηση με όνομα ή email" aria-label="Αναζήτηση μέλους" />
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
                <label for="mcode">Κωδικός μέλους</label>
                <input id="mcode" class="input code" formControlName="memberCode" inputmode="numeric" autocomplete="off"
                       maxlength="12" placeholder="10 ψηφία" />
                <span class="muted small">Ζήτα από το μέλος τον κωδικό του (Ρυθμίσεις λογαριασμού → Προφίλ), για να μη γίνει
                  καταχώριση σε λάθος λογαριασμό.</span>
              </div>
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
        <p class="empty">{{ !data.hasValue() ? 'Φόρτωση…' : search().trim() ? 'Κανένα μέλος με αυτό το όνομα ή email.' : 'Κανένα μέλος σε αυτή την κατηγορία.' }}</p>
      }
    </div>

    <!-- Πρόσφατες πληρωμές -->
    <h2>Πρόσφατες πληρωμές</h2>
    <div class="list">
      @for (p of data.value()?.payments ?? []; track p.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">
              {{ p.userName }} · {{ euros(p.amountCents) }}
              @if (p.status === 'REFUNDED') { <span class="badge badge-LOSS">ΑΚΥΡΩΘΗΚΕ</span> }
            </span>
            <span class="muted small">
              {{ shortDate(p.paidAt) }} · {{ p.method === 'VIVA' ? 'Κάρτα (Viva)' : 'Μετρητά / έμβασμα' }}
              · {{ longDate(p.periodStart) }} – {{ longDate(p.periodEnd) }}
            </span>
            @if (p.note) { <span class="muted small">{{ p.note }}</span> }
            @if (p.refundedAt) { <span class="muted small">Ακυρώθηκε στις {{ shortDate(p.refundedAt) }}</span> }
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="toggleAudit(p)" [attr.aria-expanded]="auditFor() === p.id">
              Ιστορικό
            </button>
            @if (p.status === 'PAID') {
              <button class="btn btn-small btn-ghost" type="button" (click)="refund(p)" [disabled]="busy()">Ακύρωση</button>
            }
          </div>
          @if (auditFor() === p.id) {
            <div class="audit">
              @if (auditError()) {
                <p class="error-box" role="alert">{{ auditError() }}</p>
              } @else if (audit() === null) {
                <p class="muted small">Φόρτωση…</p>
              } @else {
                @for (e of audit(); track e.id) {
                  <details class="audit-entry">
                    <summary>
                      <span class="mono">{{ clock(e.at) }}</span>
                      <strong>{{ e.kind }}</strong>
                      @if (e.response?.status) { <span class="badge" [class.badge-LOSS]="e.response!.status! >= 400">{{ e.response!.status }}</span> }
                      @if (e.outcome) { <span class="badge badge-muted">{{ e.outcome }}</span> }
                      @if (e.durationMs !== null) { <span class="muted small">{{ e.durationMs }} ms</span> }
                      @if (e.error) { <span class="badge badge-LOSS">{{ e.error.type }}</span> }
                    </summary>
                    @if (e.error) { <p class="small">{{ e.error.message }}</p> }
                    @if (e.details) { <p class="muted small">Λεπτομέρειες</p><pre>{{ pretty(e.details) }}</pre> }
                    @if (e.request) { <p class="muted small">Αίτημα · {{ e.request.method }} {{ e.request.url }}</p><pre>{{ pretty(e.request) }}</pre> }
                    @if (e.response) { <p class="muted small">Απάντηση</p><pre>{{ pretty(e.response) }}</pre> }
                    <p class="muted small">{{ e.direction }}{{ e.clientIp ? ' · IP ' + e.clientIp : '' }} · {{ e.correlationId }}</p>
                  </details>
                } @empty {
                  <p class="muted small">Καμία εγγραφή (οι πληρωμές πριν από την καταγραφή δεν έχουν ιστορικό).</p>
                }
              }
            </div>
          }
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
    .audit { flex-basis: 100%; display: flex; flex-direction: column; gap: 6px; padding-top: 10px; border-top: 1px solid var(--line); }
    .audit-entry { border: 1px solid var(--line); border-radius: 8px; padding: 6px 10px; }
    .audit-entry summary { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; cursor: pointer; }
    .audit-entry pre { overflow-x: auto; font-size: 12px; background: var(--surface-2, rgba(127, 127, 127, 0.08)); padding: 8px; border-radius: 6px; margin: 4px 0; }
    .mono { font-family: ui-monospace, monospace; font-size: 12px; }
    .segmented button { flex-shrink: 0; padding: 0 10px; }
    .search { width: 100%; margin: 10px 0 4px; }
    .code { font-family: ui-monospace, monospace; letter-spacing: 0.08em; }
  `,
})
export class AdminSubscriptions {
  private readonly api = inject(AdminApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly data = httpResource<SubscriptionOverview>(() => URLS.adminSubscriptions);
  protected readonly filter = signal<Filter>('all');
  /** Αναζήτηση μέλους με όνομα ή email (χωρίς διάκριση πεζών/κεφαλαίων και τόνων). */
  protected readonly search = signal('');
  protected readonly manualFor = signal<MemberSubscription | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  /** Ιστορικό (audit): ποια πληρωμή είναι ανοιχτή και οι εγγραφές της (null = φορτώνει). */
  protected readonly auditFor = signal<string | null>(null);
  protected readonly audit = signal<PaymentAuditEntry[] | null>(null);
  protected readonly auditError = signal('');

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
    memberCode: ['', [Validators.required, Validators.pattern(/^\s*\d(?:[\s-]?\d){9}\s*$/)]],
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
    const all = this.data.hasValue() ? this.data.value().members : [];
    const q = normalizeName(this.search());
    const members = q ? all.filter((m) => normalizeName(m.fullName).includes(q) || m.email.toLowerCase().includes(q)) : all;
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
    this.manual.reset({ months: 1, note: '', memberCode: '' });
    this.manualFor.set(m);
  }

  protected saveManual(m: MemberSubscription): void {
    const { months, note, memberCode } = this.manual.getRawValue();
    const total = euros(months * this.monthlyCents());
    if (!confirm(`Καταχώρηση πληρωμής ${total} (${months} ${months === 1 ? 'μήνας' : 'μήνες'}) για ${m.fullName};`)) return;
    this.run(this.api.addManualPayment(m.userId, months, note.trim(), memberCode.replace(/[\s-]/g, '')), `Καταχωρήθηκε πληρωμή ${total} για ${m.fullName}.`, () =>
      this.manualFor.set(null),
    );
  }

  protected toggleAudit(p: SubscriptionPayment): void {
    if (this.auditFor() === p.id) {
      this.auditFor.set(null);
      return;
    }
    this.auditFor.set(p.id);
    this.audit.set(null);
    this.auditError.set('');
    this.api.paymentAudit(p.id).subscribe({
      next: (entries) => {
        if (this.auditFor() === p.id) this.audit.set(entries);
      },
      error: (e) => {
        if (this.auditFor() === p.id) this.auditError.set(errorMessage(e));
      },
    });
  }

  /** Ώρα με δευτερόλεπτα (ώρα Ελλάδας), για να φαίνεται η σειρά των γεγονότων. */
  protected clock(iso: string): string {
    return new Date(iso).toLocaleString('el-GR', {
      timeZone: 'Europe/Athens', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit',
    });
  }

  protected pretty(value: unknown): string {
    return JSON.stringify(value, null, 2);
  }

  /** Ακύρωση πληρωμής: η συνδρομή και οι πόντοι της αφαιρούνται· τα χρήματα επιστρέφονται χωριστά. */
  protected refund(p: SubscriptionPayment): void {
    const amount = euros(p.amountCents);
    const where = p.method === 'VIVA' ? 'από τον λογαριασμό της Viva' : 'χωριστά (μετρητά / έμβασμα)';
    if (
      !confirm(
        `Ακύρωση πληρωμής ${amount} του μέλους ${p.userName};\n\n` +
          `Η πληρωμή δεν θα μετράει πια στη συνδρομή και θα αφαιρεθούν οι πόντοι που έδωσε.\n` +
          `Η επιστροφή των χρημάτων ΔΕΝ γίνεται από εδώ: κάν' την ${where}.`,
      )
    ) {
      return;
    }
    this.run(this.api.refundPayment(p.id), `Ακυρώθηκε η πληρωμή ${amount} του μέλους ${p.userName}.`);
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
