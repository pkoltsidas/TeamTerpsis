import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, shortDate, time } from '../core/format';
import { Match } from '../core/models';

/** Καταχώριση σκορ: η πιο συχνή δουλειά του admin, γι' αυτό είναι η πρώτη καρτέλα. */
@Component({
  selector: 'app-admin-results',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>Καταχώριση αποτελέσματος</h2>
      @if (pending().length === 0) {
        <p class="muted">Δεν υπάρχουν αγώνες χωρίς αποτέλεσμα. Πρόσθεσε αγώνες στην καρτέλα «Αγώνες».</p>
      } @else {
        <div class="field">
          <label for="match">Αγώνας</label>
          <select id="match" class="input" (change)="pick($event)">
            @for (m of pending(); track m.id) {
              <option [value]="m.id" [selected]="m.id === selected()?.id">{{ label(m) }}</option>
            }
          </select>
        </div>
        @if (selected(); as m) {
          <div class="score-row">
            <div class="field">
              <label for="hs">{{ m.homeTeam.name }}</label>
              <input id="hs" class="input big" type="number" min="0" inputmode="numeric" formControlName="homeScore" />
            </div>
            <span class="dash" aria-hidden="true">–</span>
            <div class="field">
              <label for="as">{{ m.awayTeam.name }}</label>
              <input id="as" class="input big" type="number" min="0" inputmode="numeric" formControlName="awayScore" />
            </div>
          </div>
        }
        @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
        @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          Αποθήκευση · ενημέρωση βαθμολογίας
        </button>
        @if (selected(); as m) {
          @if (m.status !== 'POSTPONED') {
            <button class="btn btn-ghost" type="button" (click)="postpone(m)" [disabled]="busy()">Αναβολή αγώνα</button>
          }
        }
      }
    </form>

    <h2>Τελευταία αποτελέσματα</h2>
    <div class="list">
      @for (m of finished(); track m.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ m.homeTeam.name }} {{ m.homeScore }} – {{ m.awayScore }} {{ m.awayTeam.name }}</span>
            <span class="muted small">{{ shortDate(m.kickoff) }}@if (m.round) { · {{ m.round }}η }</span>
          </div>
          <div class="row-actions">
            @if (m.homeTeam.ourTeam || m.awayTeam.ourTeam) {
              <a class="btn btn-small btn-ghost" routerLink="/admin/details" [queryParams]="{ match: m.id }">Λεπτομέρειες</a>
            }
            <button class="btn btn-small btn-ghost" type="button" (click)="undo(m)" [disabled]="busy()">Ακύρωση</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν αποτελέσματα ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .score-row { display: flex; align-items: flex-end; gap: 10px; }
    .score-row .field { flex: 1; min-width: 0; }
    .score-row label { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .big { min-height: 56px; text-align: center; font-size: 24px; font-weight: 800; }
    .dash { min-height: 56px; display: flex; align-items: center; font-size: 22px; font-weight: 800; color: var(--muted); }
  `,
})
export class AdminResults {
  private readonly api = inject(AdminApi);

  protected readonly matches = httpResource<Match[]>(() => URLS.matches('all'));
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    homeScore: [0, [Validators.required, Validators.min(0)]],
    awayScore: [0, [Validators.required, Validators.min(0)]],
  });

  private readonly matchId = signal('');

  /** Αγώνες χωρίς σκορ, πρώτα όσοι έχουν ήδη παιχτεί. */
  protected readonly pending = computed(() =>
    (this.matches.value() ?? []).filter((m) => m.status !== 'FINISHED'),
  );
  protected readonly finished = computed(() =>
    (this.matches.value() ?? []).filter((m) => m.status === 'FINISHED').reverse().slice(0, 10),
  );
  protected readonly selected = computed(() => {
    const list = this.pending();
    return list.find((m) => m.id === this.matchId()) ?? list[0] ?? null;
  });

  protected readonly shortDate = shortDate;

  protected pick(event: Event): void {
    this.matchId.set((event.target as HTMLSelectElement).value);
  }

  protected label(m: Match): string {
    const round = m.round ? `${m.round}η · ` : '';
    return `${round}${m.homeTeam.name} – ${m.awayTeam.name} (${shortDate(m.kickoff)} ${time(m.kickoff)})`;
  }

  protected save(): void {
    const m = this.selected();
    if (!m || this.form.invalid) return;
    const { homeScore, awayScore } = this.form.getRawValue();
    this.run(this.api.recordResult(m.id, homeScore, awayScore), `Αποθηκεύτηκε: ${m.homeTeam.name} ${homeScore} – ${awayScore} ${m.awayTeam.name}`);
  }

  protected postpone(m: Match): void {
    if (!confirm(`Αναβολή του αγώνα ${m.homeTeam.name} – ${m.awayTeam.name};`)) return;
    this.run(this.api.changeStatus(m.id, 'POSTPONED'), 'Ο αγώνας σημειώθηκε ως αναβληθείς.');
  }

  protected undo(m: Match): void {
    if (!confirm(`Ακύρωση του σκορ ${m.homeTeam.name} ${m.homeScore} – ${m.awayScore} ${m.awayTeam.name}; Ο αγώνας θα βγει από τη βαθμολογία.`)) return;
    this.run(this.api.changeStatus(m.id, 'SCHEDULED'), 'Το αποτέλεσμα ακυρώθηκε.');
  }

  private run(call: ReturnType<AdminApi['recordResult']>, message: string): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: () => {
        this.done.set(message);
        this.busy.set(false);
        this.matchId.set('');
        this.form.reset();
        this.matches.reload();
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
