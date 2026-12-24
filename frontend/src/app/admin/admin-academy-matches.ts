import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { TEAM_SHORT_NAME } from '../core/config';
import { errorMessage, matchDay, time } from '../core/format';
import { AcademyGroupAdmin, AcademyMatch, MatchStatus } from '../core/models';

/** Αγώνες της ακαδημίας: μόνο αντίπαλος, ώρα και σκορ (χωρίς γεγονότα, σύνθεση ή βαθμολογία). */
@Component({
  selector: 'app-admin-academy-matches',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία αγώνα' : 'Νέος αγώνας' }}</h2>
      <div class="row">
        <div class="field">
          <label for="mgroup">Τμήμα</label>
          <select id="mgroup" class="input" formControlName="groupId">
            <option value="" disabled>Διάλεξε τμήμα</option>
            @for (g of groups.value() ?? []; track g.id) { <option [value]="g.id">{{ g.name }}</option> }
          </select>
        </div>
        <div class="field">
          <label for="mopp">Αντίπαλος</label>
          <input id="mopp" class="input" formControlName="opponent" maxlength="100" />
        </div>
      </div>
      <div class="row">
        <div class="field">
          <label for="mko">Ημερομηνία και ώρα</label>
          <input id="mko" class="input" type="datetime-local" formControlName="kickoff" />
        </div>
        <div class="field">
          <label for="mcomp">Διοργάνωση (π.χ. Φιλικό, προαιρετικά)</label>
          <input id="mcomp" class="input" formControlName="competition" maxlength="80" />
        </div>
      </div>
      <div class="field">
        <label for="mvenue">Γήπεδο (προαιρετικά)</label>
        <input id="mvenue" class="input" formControlName="venue" maxlength="120" />
      </div>
      <label class="check"><input type="checkbox" formControlName="home" /> Εντός έδρας ({{ teamName }} πρώτη)</label>
      <div class="row">
        <div class="field">
          <label for="mstatus">Κατάσταση</label>
          <select id="mstatus" class="input" formControlName="status">
            <option value="SCHEDULED">Προγραμματισμένος</option>
            <option value="FINISHED">Τελείωσε</option>
            <option value="POSTPONED">Αναβλήθηκε</option>
          </select>
        </div>
        @if (status() === 'FINISHED') {
          <div class="field">
            <label for="mours">Γκολ {{ teamName }}</label>
            <input id="mours" class="input" type="number" min="0" max="99" formControlName="ourGoals" />
          </div>
          <div class="field">
            <label for="mtheirs">Γκολ αντιπάλου</label>
            <input id="mtheirs" class="input" type="number" min="0" max="99" formControlName="theirGoals" />
          </div>
        }
      </div>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη αγώνα' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Αγώνες</h2>
    <div class="list">
      @for (m of matches.value() ?? []; track m.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ m.groupName }} · {{ m.home ? teamName + ' – ' + m.opponent : m.opponent + ' – ' + teamName }}</span>
            <span class="muted small">
              {{ matchDay(m.kickoff) }} {{ time(m.kickoff) }} ·
              @switch (m.status) {
                @case ('FINISHED') { {{ m.home ? m.ourGoals + ' – ' + m.theirGoals : m.theirGoals + ' – ' + m.ourGoals }} }
                @case ('POSTPONED') { Αναβλήθηκε }
                @default { Προγραμματισμένος }
              }
            </span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(m)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(m)" [attr.aria-label]="'Διαγραφή: ' + m.groupName + ' με ' + m.opponent">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν αγώνες ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
})
export class AdminAcademyMatches {
  private readonly api = inject(AdminApi);

  protected readonly matches = httpResource<AcademyMatch[]>(() => URLS.adminAcademyMatches);
  protected readonly groups = httpResource<AcademyGroupAdmin[]>(() => URLS.adminAcademyGroups);
  protected readonly editing = signal<AcademyMatch | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    groupId: ['', Validators.required],
    opponent: ['', [Validators.required, Validators.maxLength(100)]],
    kickoff: ['', Validators.required],
    home: [true],
    venue: ['', Validators.maxLength(120)],
    competition: ['', Validators.maxLength(80)],
    status: ['SCHEDULED' as MatchStatus],
    ourGoals: [null as number | null, [Validators.min(0), Validators.max(99)]],
    theirGoals: [null as number | null, [Validators.min(0), Validators.max(99)]],
  });

  protected readonly status = toSignal(this.form.controls.status.valueChanges, { initialValue: this.form.controls.status.value });

  protected readonly teamName = TEAM_SHORT_NAME;
  protected readonly matchDay = matchDay;
  protected readonly time = time;

  protected edit(m: AcademyMatch): void {
    this.editing.set(m);
    this.form.setValue({
      groupId: m.groupId, opponent: m.opponent, kickoff: toLocalInput(m.kickoff), home: m.home,
      venue: m.venue ?? '', competition: m.competition ?? '', status: m.status,
      ourGoals: m.ourGoals, theirGoals: m.theirGoals,
    });
    this.done.set('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected cancel(): void {
    this.editing.set(null);
    this.form.reset();
  }

  protected save(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const finished = v.status === 'FINISHED';
    if (finished && (v.ourGoals == null || v.theirGoals == null)) {
      this.error.set('Για τελειωμένο αγώνα χρειάζεται το σκορ.');
      return;
    }
    const body = {
      groupId: v.groupId,
      opponent: v.opponent.trim(),
      // Η ώρα της φόρμας είναι τοπική· στέλνεται σε UTC
      kickoff: new Date(v.kickoff).toISOString(),
      home: v.home,
      venue: v.venue.trim() || null,
      competition: v.competition.trim() || null,
      status: v.status,
      ourGoals: finished ? v.ourGoals : null,
      theirGoals: finished ? v.theirGoals : null,
    };
    const current = this.editing();
    this.run(
      current ? this.api.updateAcademyMatch(current.id, body) : this.api.createAcademyMatch(body),
      current ? 'Ο αγώνας ενημερώθηκε.' : 'Ο αγώνας προστέθηκε.',
      true,
    );
  }

  protected remove(m: AcademyMatch): void {
    if (!confirm(`Διαγραφή του αγώνα ${m.groupName} με ${m.opponent}; Δεν αναιρείται.`)) return;
    this.run(this.api.deleteAcademyMatch(m.id), 'Ο αγώνας διαγράφηκε.', this.editing()?.id === m.id);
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

/** ISO (UTC) → «2026-12-22T17:30» στην τοπική ώρα, για το datetime-local. */
function toLocalInput(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
