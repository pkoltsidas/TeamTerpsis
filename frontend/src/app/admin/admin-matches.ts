import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, shortDate, time } from '../core/format';
import { Match, Round, RoundSummary, Team } from '../core/models';

/**
 * Προσθήκη αγώνα και πρόγραμμα όλης της κατηγορίας (χρειάζεται για σωστή βαθμολογία).
 * Οι αγώνες φορτώνονται ανά αγωνιστική: διαλέγεις αγωνιστική και βλέπεις μόνο τους δικούς της.
 */
@Component({
  selector: 'app-admin-matches',
  imports: [ReactiveFormsModule],
  template: `
    @if ((teams.value() ?? []).length < 2) {
      <p class="empty">Πρόσθεσε πρώτα τουλάχιστον δύο ομάδες στην καρτέλα «Ομάδες».</p>
    } @else {
      <form class="card form" [formGroup]="form" (ngSubmit)="save()">
        <h2>{{ editing() ? 'Επεξεργασία αγώνα' : 'Νέος αγώνας' }}</h2>
        <p class="muted small">Τα πεδία με <span class="req" aria-hidden="true">*</span> είναι υποχρεωτικά.</p>
        <div class="field">
          <label for="home">Γηπεδούχος <span class="req" aria-hidden="true">*</span></label>
          <select id="home" class="input" formControlName="homeTeamId" required [attr.aria-invalid]="showError('homeTeamId')">
            <option [ngValue]="''" disabled>Διάλεξε ομάδα</option>
            @for (t of teams.value(); track t.id) {
              <option [ngValue]="t.id" [disabled]="playing().has(t.id)">{{ t.name }}{{ playing().has(t.id) ? ' · παίζει ήδη στην ' + current() + 'η' : '' }}</option>
            }
          </select>
          @if (showError('homeTeamId')) { <span class="field-error">Διάλεξε γηπεδούχο ομάδα.</span> }
        </div>
        <div class="field">
          <label for="away">Φιλοξενούμενος <span class="req" aria-hidden="true">*</span></label>
          <select id="away" class="input" formControlName="awayTeamId" required [attr.aria-invalid]="showError('awayTeamId')">
            <option [ngValue]="''" disabled>Διάλεξε ομάδα</option>
            @for (t of teams.value(); track t.id) {
              <option [ngValue]="t.id" [disabled]="playing().has(t.id)">{{ t.name }}{{ playing().has(t.id) ? ' · παίζει ήδη στην ' + current() + 'η' : '' }}</option>
            }
          </select>
          @if (showError('awayTeamId')) { <span class="field-error">Διάλεξε φιλοξενούμενη ομάδα.</span> }
          @if (sameTeams()) { <span class="field-error">Πρέπει να είναι διαφορετική από τη γηπεδούχο.</span> }
        </div>
        <div class="row">
          <div class="field">
            <label for="kickoff">Ημερομηνία και ώρα <span class="req" aria-hidden="true">*</span></label>
            <input id="kickoff" class="input" type="datetime-local" formControlName="kickoff" required [attr.aria-invalid]="showError('kickoff')" />
            @if (showError('kickoff')) { <span class="field-error">Συμπλήρωσε ημερομηνία και ώρα.</span> }
          </div>
          <div class="field" style="flex: 0 0 120px">
            <label for="round">Αγωνιστική <span class="req" aria-hidden="true">*</span></label>
            <input id="round" class="input" type="number" min="1" step="1" inputmode="numeric" formControlName="round" required [attr.aria-invalid]="showError('round')" />
            @if (showError('round')) { <span class="field-error">Από 1 και πάνω.</span> }
          </div>
        </div>
        <div class="field">
          <label for="venue">Γήπεδο (προαιρετικό)</label>
          <input id="venue" class="input" formControlName="venue" />
        </div>
        @if (roundFull()) {
          <p class="warn" role="status">Η {{ current() }}η αγωνιστική έχει ήδη όλους τους αγώνες της ({{ roundMatches.value()?.maxMatches }}).
            Διάλεξε άλλη αγωνιστική.</p>
        }
        @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
        @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
        <div class="form-actions">
          <button class="btn btn-primary" type="submit" [disabled]="busy()">
            {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη αγώνα' }}
          </button>
          @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
        </div>
      </form>
    }

    <nav class="rounds" aria-label="Αγωνιστικές">
      @for (r of summary.value() ?? []; track r.round) {
        <button type="button" class="round-chip" [class.active]="r.round === current()"
                [attr.aria-current]="r.round === current() ? 'true' : null" (click)="goTo(r.round)">
          <span class="r-no">{{ r.round }}η</span>
          <span class="r-count">{{ r.total }} αγ.</span>
        </button>
      }
      <button type="button" class="round-chip new" [class.active]="current() === nextRound()"
              (click)="goTo(nextRound())" [attr.aria-label]="'Νέα αγωνιστική (' + nextRound() + 'η)'">
        <span class="r-no">+</span>
        <span class="r-count">{{ nextRound() }}η</span>
      </button>
    </nav>

    <div class="round-head">
      <button class="btn btn-small btn-ghost" type="button" (click)="goTo(current() - 1)" [disabled]="current() <= 1" aria-label="Προηγούμενη αγωνιστική">‹</button>
      <div class="round-title">
        <h2>{{ current() }}η αγωνιστική</h2>
        @if (roundMatches.value(); as r) {
          <span class="muted small">{{ r.total }} / {{ r.maxMatches }} αγώνες@if (r.total >= r.maxMatches) { · πλήρης }</span>
        }
      </div>
      <button class="btn btn-small btn-ghost" type="button" (click)="goTo(current() + 1)" [disabled]="current() >= nextRound()" aria-label="Επόμενη αγωνιστική">›</button>
    </div>

    <div class="list">
      @if (roundMatches.value(); as r) {
        @for (m of r.matches; track m.id) {
          <div class="list-row">
            <div class="info">
              <span class="name">{{ m.homeTeam.name }} – {{ m.awayTeam.name }}</span>
              <span class="muted small">
                {{ shortDate(m.kickoff) }} {{ time(m.kickoff) }}@if (m.venue) { · {{ m.venue }} }
                @if (m.status === 'FINISHED') { · {{ m.homeScore }}–{{ m.awayScore }} }
                @if (m.status === 'POSTPONED') { · αναβλήθηκε }
              </span>
            </div>
            <div class="row-actions">
              <button class="btn btn-small btn-ghost" type="button" (click)="edit(m)">Επεξεργασία</button>
              <button class="btn btn-small btn-danger" type="button" (click)="remove(m)">Διαγραφή</button>
            </div>
          </div>
        } @empty {
          <p class="empty">Δεν υπάρχουν αγώνες σε αυτή την αγωνιστική. Πρόσθεσέ τους από τη φόρμα επάνω.</p>
        }
        @if (r.bye) {
          <div class="list-row bye">
            <div class="info">
              <span class="name">{{ r.bye.name }}</span>
              <span class="muted small">Δεν αγωνίζεται σε αυτή την αγωνιστική</span>
            </div>
            <span class="bye-tag">ΡΕΠΟ</span>
          </div>
        }
      } @else if (roundMatches.isLoading()) {
        <div class="skeleton" style="min-height: 120px"></div>
      } @else if (roundMatches.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκαν οι αγώνες της αγωνιστικής.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .req { color: var(--loss-fg); font-weight: 800; }
    .field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }
    [aria-invalid='true'] { border-color: var(--loss-fg); }
    .rounds { display: flex; gap: 6px; overflow-x: auto; padding-bottom: 4px; }
    .round-chip { flex: 0 0 auto; display: flex; flex-direction: column; align-items: center; gap: 2px; min-width: 52px;
      padding: 6px 10px; border-radius: 12px; border: 1px solid var(--line); background: transparent; color: inherit; cursor: pointer; }
    .round-chip.new { border-style: dashed; }
    .round-chip .r-no { font-weight: 800; }
    .round-chip .r-count { font-size: 12px; color: var(--muted); }
    .round-chip.active { background: var(--brand); color: #fff; border-color: transparent; }
    .round-chip.active .r-count { color: inherit; opacity: .8; }
    .round-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
    .round-title { text-align: center; }
    .round-title h2 { margin: 0; }
    .bye { border-style: dashed; }
    .warn { background: #fff4d6; color: #6b4b00; border-radius: 12px; padding: 10px 12px; font-size: 14px; margin: 0; }
    .bye-tag { font-weight: 800; font-size: 13px; letter-spacing: .04em; padding: 4px 10px; border-radius: 8px; background: var(--bg); }
  `,
})
export class AdminMatches {
  private readonly api = inject(AdminApi);
  private readonly router = inject(Router);

  /** Από το URL: /admin/matches?round=3 */
  readonly round = input<string>();

  protected readonly teams = httpResource<Team[]>(() => URLS.teams);
  /** Μόνο οι αριθμοί των αγωνιστικών, χωρίς αγώνες. */
  protected readonly summary = httpResource<RoundSummary[]>(() => URLS.adminRoundSummary);

  /** Η αγωνιστική του URL· αλλιώς η πρώτη που δεν έχει ολοκληρωθεί· αλλιώς η τελευταία· αλλιώς η 1η. */
  protected readonly current = computed(() => {
    const wanted = Math.trunc(Number(this.round()));
    if (wanted >= 1) return wanted;
    const list = this.summary.value() ?? [];
    return (list.find((r) => r.finished < r.total) ?? list.at(-1))?.round ?? 1;
  });

  /** Η επόμενη κενή αγωνιστική (για να ξεκινήσεις καινούργια). */
  protected readonly nextRound = computed(() => Math.max(0, ...(this.summary.value() ?? []).map((r) => r.round)) + 1);

  /** Οι αγώνες ΜΟΝΟ της επιλεγμένης αγωνιστικής. */
  protected readonly roundMatches = httpResource<Round>(() => URLS.adminRound(this.current()));

  protected readonly editing = signal<Match | null>(null);

  /** Οι ομάδες που έχουν ήδη αγώνα στην αγωνιστική που βλέπεις (εκτός από τον αγώνα που αλλάζεις). */
  protected readonly playing = computed(() => {
    const r = this.roundMatches.value();
    const editingId = this.editing()?.id;
    const ids = new Set<string>();
    if (!r || r.round !== this.formRound()) return ids;
    for (const m of r.matches) {
      if (m.id === editingId) continue;
      ids.add(m.homeTeam.id);
      ids.add(m.awayTeam.id);
    }
    return ids;
  });

  /** Νέος αγώνας σε αγωνιστική που έχει ήδη (ομάδες / 2) αγώνες. */
  protected readonly roundFull = computed(() => {
    const r = this.roundMatches.value();
    return !this.editing() && !!r && r.round === this.formRound() && r.total >= r.maxMatches;
  });
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  protected readonly shortDate = shortDate;
  protected readonly time = time;

  protected readonly form = inject(NonNullableFormBuilder).group({
    homeTeamId: ['', Validators.required],
    awayTeamId: ['', Validators.required],
    kickoff: ['', Validators.required],
    round: [null as number | null, [Validators.required, Validators.min(1)]],
    venue: [''],
  });

  /** Η αγωνιστική που γράφει η φόρμα, ως signal. */
  private readonly formRound = toSignal(this.form.controls.round.valueChanges, { initialValue: this.form.controls.round.value });

  constructor() {
    // Σε νέο αγώνα, η αγωνιστική της φόρμας ακολουθεί αυτή που βλέπεις.
    effect(() => {
      const r = this.current();
      untracked(() => {
        if (!this.editing()) this.form.controls.round.setValue(r);
      });
    });
  }

  protected goTo(round: number): void {
    if (round < 1) return;
    this.router.navigate([], { queryParams: { round }, replaceUrl: true });
  }

  /** Το λάθος ενός πεδίου φαίνεται αφού το πειράξει ο χρήστης ή πατήσει «Προσθήκη». */
  protected showError(name: 'homeTeamId' | 'awayTeamId' | 'kickoff' | 'round'): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  protected sameTeams(): boolean {
    const v = this.form.getRawValue();
    return !!v.homeTeamId && v.homeTeamId === v.awayTeamId;
  }

  protected edit(m: Match): void {
    this.editing.set(m);
    this.form.setValue({
      homeTeamId: m.homeTeam.id,
      awayTeamId: m.awayTeam.id,
      kickoff: m.kickoff.slice(0, 16), // "2026-12-14T15:00" για το datetime-local
      round: m.round,
      venue: m.venue ?? '',
    });
    this.done.set('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected cancel(): void {
    this.editing.set(null);
    this.form.reset({ round: this.current() });
  }

  protected save(): void {
    if (this.form.invalid || this.sameTeams()) {
      this.form.markAllAsTouched(); // δείχνει ποια πεδία λείπουν
      this.error.set('Συμπλήρωσε ομάδες, ημερομηνία/ώρα και αγωνιστική.');
      return;
    }
    const v = this.form.getRawValue();
    const body = {
      homeTeamId: v.homeTeamId,
      awayTeamId: v.awayTeamId,
      kickoff: v.kickoff,
      round: v.round!,
      venue: v.venue.trim() || null,
    };
    const current = this.editing();
    this.run(
      current ? this.api.updateMatch(current.id, body) : this.api.createMatch(body),
      current ? 'Ο αγώνας ενημερώθηκε.' : `Ο αγώνας προστέθηκε στην ${body.round}η αγωνιστική.`,
      true,
      body.round,
    );
  }

  protected remove(m: Match): void {
    if (!confirm(`Διαγραφή του αγώνα ${m.homeTeam.name} – ${m.awayTeam.name}; Αν έχει σκορ, θα βγει και από τη βαθμολογία.`)) return;
    this.run(this.api.deleteMatch(m.id), 'Ο αγώνας διαγράφηκε.', this.editing()?.id === m.id);
  }

  private run(call: Observable<unknown>, message: string, resetForm: boolean, showRound?: number): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(message);
        if (showRound && showRound !== this.current()) this.goTo(showRound);
        if (resetForm) this.cancel();
        this.summary.reload();
        this.roundMatches.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
