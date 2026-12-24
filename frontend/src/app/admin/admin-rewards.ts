import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { RewardsStatus } from '../core/rewards-status.service';
import { errorMessage, normalizeName, shortDate } from '../core/format';
import { MemberPoints, Redemption, RedemptionStatus, RewardItem, RewardsOverview } from '../core/models';

const STATUS: Record<RedemptionStatus, { label: string; cls: string }> = {
  PENDING: { label: 'ΣΕ ΑΝΑΜΟΝΗ', cls: 'badge badge-DRAW' },
  COMPLETED: { label: 'ΠΑΡΑΔΟΘΗΚΕ', cls: 'badge badge-WIN' },
  REJECTED: { label: 'ΑΠΟΡΡΙΦΘΗΚΕ', cls: 'badge badge-LOSS' },
  CANCELLED: { label: 'ΑΚΥΡΩΣΕ Ο ΧΡΗΣΤΗΣ', cls: 'badge badge-muted' },
};

/**
 * Επιβραβεύσεις: αιτήματα εξαργύρωσης (ο admin παραδίδει το δώρο και αφαιρεί τους πόντους),
 * πόντοι ανά ενέργεια, κατάλογος δώρων, πόντοι μελών και διορθώσεις.
 */
@Component({
  selector: 'app-admin-rewards',
  imports: [ReactiveFormsModule, FormsModule],
  template: `
    @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
    @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }

    <!-- Αιτήματα σε αναμονή -->
    <h2>Αιτήματα εξαργύρωσης{{ pending().length ? ' · ' + pending().length + ' σε αναμονή' : '' }}</h2>
    <div class="list">
      @for (q of pending(); track q.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ q.rewardName }} · {{ q.costPoints }} πόντοι</span>
            <span class="muted small">{{ q.userName }} · {{ q.userEmail }}</span>
            <span class="muted small">Ζητήθηκε {{ shortDate(q.requestedAt) }} · υπόλοιπο μέλους: {{ balanceOf(q.userId) }} πόντοι</span>
          </div>
          <div class="resolve">
            <input class="input code" [(ngModel)]="codes[q.id]" inputmode="numeric" autocomplete="off" maxlength="12"
                   placeholder="Κωδικός μέλους (10 ψηφία)" [attr.aria-label]="'Κωδικός μέλους του/της ' + q.userName" />
            <input class="input" [(ngModel)]="notes[q.id]" maxlength="200" placeholder="Σημείωση για το μέλος (προαιρετικά)"
                   [attr.aria-label]="'Σημείωση για ' + q.userName" />
            <div class="row-actions">
              <button class="btn btn-small btn-ghost" type="button" (click)="reject(q)" [disabled]="busy()">Απόρριψη</button>
              <button class="btn btn-small btn-primary" type="button" (click)="complete(q)" [disabled]="busy() || !validCode(codes[q.id])"
                      title="Γράψε πρώτα τον κωδικό μέλους που θα σου δώσει">
                Παραδόθηκε · −{{ q.costPoints }}
              </button>
            </div>
            <span class="muted small code-hint">Για την παράδοση ζήτα από το μέλος τον κωδικό μέλους του (Ρυθμίσεις λογαριασμού → Προφίλ).</span>
          </div>
        </div>
      } @empty {
        <p class="empty">{{ data.hasValue() ? 'Κανένα αίτημα σε αναμονή.' : 'Φόρτωση…' }}</p>
      }
    </div>

    <!-- Πόντοι ανά ενέργεια -->
    <form class="card form" [formGroup]="rules" (ngSubmit)="saveRules()">
      <h2>Πόντοι ανά ενέργεια</h2>
      <div class="grid3">
        <div class="field">
          <label for="goal">Γκολ αγαπημένου</label>
          <input id="goal" class="input" type="number" inputmode="numeric" min="0" max="10000" formControlName="pointsPerGoal" />
        </div>
        <div class="field">
          <label for="assist">Ασίστ αγαπημένου</label>
          <input id="assist" class="input" type="number" inputmode="numeric" min="0" max="10000" formControlName="pointsPerAssist" />
        </div>
        <div class="field">
          <label for="ontime">Συνδρομή στην ώρα της (ανά μήνα)</label>
          <input id="ontime" class="input" type="number" inputmode="numeric" min="0" max="10000" formControlName="pointsPerOnTimeMonth" />
        </div>
        <div class="field">
          <label for="cleansheet">Ανέπαφη εστία (τερματοφύλακας)</label>
          <input id="cleansheet" class="input" type="number" inputmode="numeric" min="0" max="10000" formControlName="pointsPerCleanSheet" />
        </div>
        <div class="field">
          <label for="pensave">Απόκρουση πέναλτι</label>
          <input id="pensave" class="input" type="number" inputmode="numeric" min="0" max="10000" formControlName="pointsPerPenaltySave" />
        </div>
      </div>
      <span class="muted small">Ανέπαφη εστία: ο τερματοφύλακας πρέπει να είναι βασικός στη σύνθεση ή να μπήκε με αλλαγή.</span>
      <span class="muted small">Ισχύουν από εδώ και πέρα· όσοι πόντοι έχουν ήδη δοθεί δεν αλλάζουν. 0 = δεν δίνει πόντους.</span>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="rules.invalid || busy() || rules.pristine">Αποθήκευση</button>
      </div>
    </form>

    <!-- Κατάλογος δώρων -->
    <h2>Κατάλογος δώρων</h2>
    <div class="list">
      @for (item of data.value()?.catalog ?? []; track item.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ item.name }} · {{ item.costPoints }} πόντοι</span>
            @if (item.description) { <span class="muted small">{{ item.description }}</span> }
            @if (!item.active) { <span class="small"><span class="badge badge-muted">ΑΝΕΝΕΡΓΟ</span> δεν φαίνεται στα μέλη</span> }
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(item)" [disabled]="busy()">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(item)" [disabled]="busy()">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">{{ data.hasValue() ? 'Δεν υπάρχουν δώρα ακόμα.' : 'Φόρτωση…' }}</p>
      }
    </div>
    <form class="card form" [formGroup]="item" (ngSubmit)="saveItem()">
      <h2>{{ editing() ? 'Επεξεργασία δώρου' : 'Νέο δώρο' }}</h2>
      <div class="field">
        <label for="iname">Όνομα</label>
        <input id="iname" class="input" formControlName="name" maxlength="100" placeholder="π.χ. Δωρεάν εισιτήριο αγώνα" />
      </div>
      <div class="field">
        <label for="idesc">Περιγραφή (προαιρετικά)</label>
        <input id="idesc" class="input" formControlName="description" maxlength="500" placeholder="π.χ. Παιδικό μέγεθος της επιλογής σου" />
      </div>
      <div class="field">
        <label for="icost">Κόστος σε πόντους</label>
        <input id="icost" class="input" type="number" inputmode="numeric" min="1" formControlName="costPoints" />
      </div>
      <label class="check"><input type="checkbox" formControlName="active" /> Ενεργό (φαίνεται στα μέλη)</label>
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="item.invalid || busy()">{{ editing() ? 'Αποθήκευση' : 'Προσθήκη δώρου' }}</button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="resetItem()">Άκυρο</button> }
      </div>
    </form>

    <!-- Μέλη -->
    <h2>Πόντοι μελών</h2>
    <input class="input" type="search" [(ngModel)]="search" placeholder="Αναζήτηση με όνομα ή email" aria-label="Αναζήτηση μέλους" />
    <div class="list">
      @for (m of members(); track m.userId) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ m.fullName }} · {{ m.balance }} πόντοι</span>
            <span class="muted small">{{ m.email }}</span>
            <span class="muted small">
              Αγαπημένος: {{ m.favoritePlayerName ?? '—' }}
              @if (m.reserved) { · {{ m.reserved }} δεσμευμένοι }
            </span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="openAdjust(m)" [disabled]="busy()">Διόρθωση</button>
          </div>
          @if (adjustFor()?.userId === m.userId) {
            <form class="inline" [formGroup]="adjust" (ngSubmit)="saveAdjust(m)">
              <div class="field">
                <label for="apts">Πόντοι (αρνητικό για αφαίρεση)</label>
                <input id="apts" class="input" type="number" inputmode="numeric" formControlName="points" />
              </div>
              <div class="field">
                <label for="anote">Αιτιολογία (τη βλέπει το μέλος)</label>
                <input id="anote" class="input" formControlName="note" maxlength="200" placeholder="π.χ. Βοήθεια στο τουρνουά" />
              </div>
              <div class="form-actions">
                <button class="btn btn-primary" type="submit" [disabled]="adjust.invalid || !adjust.value.points || busy()">Καταχώρηση</button>
                <button class="btn btn-ghost" type="button" (click)="adjustFor.set(null)">Άκυρο</button>
              </div>
            </form>
          }
        </div>
      } @empty {
        <p class="empty">{{ data.hasValue() ? 'Κανένα μέλος.' : 'Φόρτωση…' }}</p>
      }
    </div>

    <!-- Ιστορικό αιτημάτων -->
    <h2>Ιστορικό αιτημάτων</h2>
    <div class="list">
      @for (q of data.value()?.recent ?? []; track q.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ q.rewardName }} · {{ q.userName }}</span>
            <span class="muted small">
              <span [class]="status[q.status].cls">{{ status[q.status].label }}</span>
              {{ q.resolvedAt ? shortDate(q.resolvedAt) : '' }} · {{ q.costPoints }} πόντοι
            </span>
            @if (q.adminNote) { <span class="muted small">{{ q.adminNote }}</span> }
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν διεκπεραιωμένα αιτήματα ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .list-row { flex-wrap: wrap; }
    .resolve { flex-basis: 100%; display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
    .resolve .input { flex: 1; min-width: 200px; }
    .resolve .input.code { flex: 0 1 230px; font-family: ui-monospace, monospace; letter-spacing: 0.06em; }
    .code-hint { flex-basis: 100%; }
    .inline { flex-basis: 100%; display: flex; flex-direction: column; gap: 10px; padding-top: 10px; border-top: 1px solid var(--line); }
    .grid3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; }
    .check { display: flex; align-items: center; gap: 8px; font-weight: 600; }
    @media (max-width: 640px) { .grid3 { grid-template-columns: 1fr; } }
  `,
})
export class AdminRewards {
  private readonly api = inject(AdminApi);
  private readonly rewardsStatus = inject(RewardsStatus);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly data = httpResource<RewardsOverview>(() => URLS.adminRewards);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  protected readonly editing = signal<RewardItem | null>(null);
  protected readonly adjustFor = signal<MemberPoints | null>(null);
  protected readonly search = signal('');
  /** Η σημείωση που γράφει ο admin σε κάθε αίτημα. */
  protected notes: Record<string, string> = {};
  /** Ο κωδικός μέλους που δίνει όποιος παραλαμβάνει το δώρο: πρέπει να ταιριάζει με τον λογαριασμό του αιτήματος. */
  protected codes: Record<string, string> = {};

  protected readonly status = STATUS;
  protected readonly shortDate = shortDate;

  protected readonly rules = this.fb.group({
    pointsPerGoal: [10, [Validators.required, Validators.min(0), Validators.max(10000)]],
    pointsPerAssist: [5, [Validators.required, Validators.min(0), Validators.max(10000)]],
    pointsPerOnTimeMonth: [20, [Validators.required, Validators.min(0), Validators.max(10000)]],
    pointsPerCleanSheet: [10, [Validators.required, Validators.min(0), Validators.max(10000)]],
    pointsPerPenaltySave: [10, [Validators.required, Validators.min(0), Validators.max(10000)]],
  });
  protected readonly item = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    description: ['', Validators.maxLength(500)],
    costPoints: [100, [Validators.required, Validators.min(1), Validators.max(1_000_000)]],
    active: [true],
  });
  protected readonly adjust = this.fb.group({
    points: [0, [Validators.required, Validators.min(-1_000_000), Validators.max(1_000_000)]],
    note: ['', [Validators.required, Validators.maxLength(200)]],
  });

  protected readonly pending = computed(() => (this.data.hasValue() ? this.data.value().pending : []));

  protected readonly members = computed(() => {
    const all = this.data.hasValue() ? this.data.value().members : [];
    const q = normalizeName(this.search());
    return q ? all.filter((m) => normalizeName(m.fullName).includes(q) || m.email.toLowerCase().includes(q)) : all;
  });

  constructor() {
    // Η φόρμα κανόνων παίρνει τις αποθηκευμένες τιμές μόλις φορτωθούν (και μετά από κάθε αλλαγή).
    effect(() => {
      if (this.data.hasValue()) this.rules.reset(this.data.value().rules);
    });
  }

  protected balanceOf(userId: string): number {
    return this.data.value()?.members.find((m) => m.userId === userId)?.balance ?? 0;
  }

  // ---------- Αιτήματα ----------

  protected complete(q: Redemption): void {
    if (!confirm(`Παραδόθηκε το «${q.rewardName}» στον/στην ${q.userName};\nΘα αφαιρεθούν ${q.costPoints} πόντοι από το πορτοφόλι του/της.`)) return;
    this.run(this.api.completeRedemption(q.id, (this.notes[q.id] ?? '').trim(), (this.codes[q.id] ?? '').replace(/[\s-]/g, '')),
      `Παραδόθηκε: «${q.rewardName}» σε ${q.userName} (−${q.costPoints} πόντοι).`);
  }

  protected validCode(code: string | undefined): boolean {
    return /^\d{10}$/.test((code ?? '').replace(/[\s-]/g, ''));
  }

  protected reject(q: Redemption): void {
    if (!confirm(`Απόρριψη του αιτήματος του/της ${q.userName} για «${q.rewardName}»;\nΟι πόντοι αποδεσμεύονται.`)) return;
    this.run(this.api.rejectRedemption(q.id, (this.notes[q.id] ?? '').trim()), 'Το αίτημα απορρίφθηκε.');
  }

  // ---------- Κανόνες ----------

  protected saveRules(): void {
    if (this.rules.invalid) return;
    this.run(this.api.setRewardRules(this.rules.getRawValue()), 'Οι πόντοι ανά ενέργεια αποθηκεύτηκαν.');
  }

  // ---------- Κατάλογος ----------

  protected edit(item: RewardItem): void {
    this.editing.set(item);
    this.item.reset({ name: item.name, description: item.description ?? '', costPoints: item.costPoints, active: item.active });
  }

  protected resetItem(): void {
    this.editing.set(null);
    this.item.reset({ name: '', description: '', costPoints: 100, active: true });
  }

  protected saveItem(): void {
    if (this.item.invalid) return;
    const v = this.item.getRawValue();
    const body = { name: v.name.trim(), description: v.description.trim() || null, costPoints: v.costPoints, active: v.active };
    const current = this.editing();
    this.run(
      current ? this.api.updateReward(current.id, body) : this.api.createReward(body),
      current ? `Το «${body.name}» αποθηκεύτηκε.` : `Το «${body.name}» προστέθηκε στον κατάλογο.`,
      () => this.resetItem(),
    );
  }

  protected remove(item: RewardItem): void {
    if (!confirm(`Διαγραφή του «${item.name}» από τον κατάλογο;`)) return;
    this.run(this.api.deleteReward(item.id), `Το «${item.name}» διαγράφηκε.`, () => {
      if (this.editing()?.id === item.id) this.resetItem();
    });
  }

  // ---------- Διορθώσεις ----------

  protected openAdjust(m: MemberPoints): void {
    this.adjust.reset({ points: 0, note: '' });
    this.adjustFor.set(m);
  }

  protected saveAdjust(m: MemberPoints): void {
    const { points, note } = this.adjust.getRawValue();
    const text = points > 0 ? `Προσθήκη ${points} πόντων` : `Αφαίρεση ${-points} πόντων`;
    if (!confirm(`${text} για ${m.fullName};`)) return;
    this.run(this.api.adjustPoints(m.userId, points, note.trim()), `${text} για ${m.fullName}.`, () => this.adjustFor.set(null));
  }

  private run(call: Observable<RewardsOverview>, success: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: (overview) => {
        this.busy.set(false);
        this.data.set(overview);
        this.done.set(success);
        // Το νούμερο στην καρτέλα «Επιβραβεύσεις» να ακολουθεί την ολοκλήρωση / απόρριψη
        this.rewardsStatus.refresh();
        after?.();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
