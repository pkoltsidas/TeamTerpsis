import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, shortDate, time } from '../core/format';
import { Match, Team } from '../core/models';

/** Το πρόγραμμα όλης της κατηγορίας (χρειάζεται για να βγαίνει σωστή βαθμολογία). */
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
            @for (t of teams.value(); track t.id) { <option [ngValue]="t.id">{{ t.name }}</option> }
          </select>
          @if (showError('homeTeamId')) { <span class="field-error">Διάλεξε γηπεδούχο ομάδα.</span> }
        </div>
        <div class="field">
          <label for="away">Φιλοξενούμενος <span class="req" aria-hidden="true">*</span></label>
          <select id="away" class="input" formControlName="awayTeamId" required [attr.aria-invalid]="showError('awayTeamId')">
            <option [ngValue]="''" disabled>Διάλεξε ομάδα</option>
            @for (t of teams.value(); track t.id) { <option [ngValue]="t.id">{{ t.name }}</option> }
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

    <h2>Πρόγραμμα</h2>
    <div class="list">
      @for (m of matches.value() ?? []; track m.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ m.homeTeam.name }} – {{ m.awayTeam.name }}</span>
            <span class="muted small">
              {{ shortDate(m.kickoff) }} {{ time(m.kickoff) }}@if (m.round) { · {{ m.round }}η }
              @if (m.status === 'FINISHED') { · {{ m.homeScore }}–{{ m.awayScore }} }
              @if (m.status === 'POSTPONED') { · αναβλήθηκε }
            </span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(m)">Αλλαγή</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(m)">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν αγώνες.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .req { color: var(--loss-fg); font-weight: 800; }
    .field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }
    [aria-invalid='true'] { border-color: var(--loss-fg); }
  `,
})
export class AdminMatches {
  private readonly api = inject(AdminApi);

  protected readonly teams = httpResource<Team[]>(() => URLS.teams);
  protected readonly matches = httpResource<Match[]>(() => URLS.matches('all'));
  protected readonly editing = signal<Match | null>(null);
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
    this.form.reset();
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
      current ? 'Ο αγώνας ενημερώθηκε.' : 'Ο αγώνας προστέθηκε.',
      true,
    );
  }

  protected remove(m: Match): void {
    if (!confirm(`Διαγραφή του αγώνα ${m.homeTeam.name} – ${m.awayTeam.name}; Αν έχει σκορ, θα βγει και από τη βαθμολογία.`)) return;
    this.run(this.api.deleteMatch(m.id), 'Ο αγώνας διαγράφηκε.', this.editing()?.id === m.id);
  }

  private run(call: Observable<unknown>, message: string, resetForm: boolean): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(message);
        if (resetForm) this.cancel();
        this.matches.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
