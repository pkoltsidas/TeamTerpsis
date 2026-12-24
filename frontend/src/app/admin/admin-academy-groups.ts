import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { AcademyGroupAdmin, WEEKDAYS, Weekday } from '../core/models';

/** Τμήματα της ακαδημίας, με τις ώρες προπονήσεων μέσα στην ίδια φόρμα. */
@Component({
  selector: 'app-admin-academy-groups',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία τμήματος' : 'Νέο τμήμα' }}</h2>
      <div class="field">
        <label for="gname">Όνομα (π.χ. Κ12)</label>
        <input id="gname" class="input" formControlName="name" maxlength="40" />
      </div>
      <div class="row">
        <div class="field">
          <label for="gfrom">Γεννημένοι από (έτος, προαιρετικά)</label>
          <input id="gfrom" class="input" type="number" min="1990" max="2100" formControlName="birthYearFrom" />
        </div>
        <div class="field">
          <label for="gto">έως (έτος, προαιρετικά)</label>
          <input id="gto" class="input" type="number" min="1990" max="2100" formControlName="birthYearTo" />
        </div>
      </div>
      <div class="field">
        <label for="gdesc">Περιγραφή (προαιρετικά)</label>
        <textarea id="gdesc" class="input" formControlName="description" maxlength="500" rows="3"></textarea>
      </div>

      <fieldset class="sessions" formArrayName="sessions">
        <legend>Ώρες προπονήσεων</legend>
        @for (s of form.controls.sessions.controls; track s; let i = $index) {
          <div class="session" [formGroupName]="i">
            <select class="input" formControlName="day" [attr.aria-label]="'Ημέρα, γραμμή ' + (i + 1)">
              @for (d of weekdays; track d.value) { <option [value]="d.value">{{ d.label }}</option> }
            </select>
            <input class="input" type="time" formControlName="start" [attr.aria-label]="'Έναρξη, γραμμή ' + (i + 1)" />
            <input class="input" type="time" formControlName="end" [attr.aria-label]="'Λήξη, γραμμή ' + (i + 1)" />
            <input class="input venue" formControlName="venue" maxlength="120" placeholder="Γήπεδο" [attr.aria-label]="'Γήπεδο, γραμμή ' + (i + 1)" />
            <button class="btn btn-small btn-danger" type="button" (click)="removeSession(i)" [attr.aria-label]="'Αφαίρεση γραμμής ' + (i + 1)">✕</button>
          </div>
        } @empty {
          <p class="muted small">Δεν έχουν μπει ώρες.</p>
        }
        <button class="btn btn-small btn-ghost add" type="button" (click)="addSession()">+ Προσθήκη ώρας</button>
      </fieldset>

      <label class="check"><input type="checkbox" formControlName="active" /> Ενεργό (φαίνεται στη σελίδα «Ακαδημία»)</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη τμήματος' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Τμήματα</h2>
    <div class="list">
      @for (g of groups.value() ?? []; track g.id; let first = $first, last = $last, i = $index) {
        <div class="list-row" [style.opacity]="g.active ? 1 : 0.6">
          <div class="info">
            <span class="name">{{ g.name }}</span>
            <span class="muted small">
              {{ g.birthYears ? 'Γεννημένοι ' + g.birthYears + ' · ' : '' }}{{ g.sessions.length }} {{ g.sessions.length === 1 ? 'προπόνηση' : 'προπονήσεις' }}{{ g.active ? '' : ' · ανενεργό' }}
            </span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="move(i, -1)" [disabled]="first || busy()" [attr.aria-label]="'Πιο πάνω: ' + g.name">↑</button>
            <button class="btn btn-small btn-ghost" type="button" (click)="move(i, 1)" [disabled]="last || busy()" [attr.aria-label]="'Πιο κάτω: ' + g.name">↓</button>
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(g)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(g)" [attr.aria-label]="'Διαγραφή: ' + g.name">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν τμήματα ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .sessions { border: 1px solid var(--line); border-radius: 12px; padding: 12px; margin: 0; display: flex; flex-direction: column; gap: 8px; }
    legend { font-size: 14px; font-weight: 600; color: var(--ink-2); padding: 0 4px; }
    .session { display: grid; grid-template-columns: 1.2fr 1fr 1fr 1.6fr auto; gap: 6px; align-items: center; }
    .add { align-self: flex-start; }
    @media (max-width: 599px) {
      .session { grid-template-columns: 1fr 1fr; padding-bottom: 8px; border-bottom: 1px solid var(--line); }
      .session .venue { grid-column: 1 / -1; }
    }
  `,
})
export class AdminAcademyGroups {
  private readonly api = inject(AdminApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly groups = httpResource<AcademyGroupAdmin[]>(() => URLS.adminAcademyGroups);
  protected readonly weekdays = WEEKDAYS;
  protected readonly editing = signal<AcademyGroupAdmin | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(40)]],
    birthYearFrom: [null as number | null, [Validators.min(1990), Validators.max(2100)]],
    birthYearTo: [null as number | null, [Validators.min(1990), Validators.max(2100)]],
    description: ['', Validators.maxLength(500)],
    active: [true],
    sessions: this.fb.array([] as ReturnType<AdminAcademyGroups['session']>[]),
  });

  private session(day: Weekday = 'MONDAY', start = '17:30', end = '19:00', venue = '') {
    return this.fb.group({
      day: [day, Validators.required],
      start: [start, Validators.required],
      end: [end, Validators.required],
      venue: [venue, Validators.maxLength(120)],
    });
  }

  protected addSession(): void {
    this.form.controls.sessions.push(this.session());
  }

  protected removeSession(i: number): void {
    this.form.controls.sessions.removeAt(i);
  }

  protected edit(g: AcademyGroupAdmin): void {
    this.editing.set(g);
    this.form.controls.sessions.clear();
    for (const s of g.sessions) this.form.controls.sessions.push(this.session(s.day, s.start, s.end, s.venue ?? ''));
    this.form.patchValue({
      name: g.name, birthYearFrom: g.birthYearFrom, birthYearTo: g.birthYearTo,
      description: g.description ?? '', active: g.active,
    });
    this.done.set('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected cancel(): void {
    this.editing.set(null);
    this.form.controls.sessions.clear();
    this.form.reset();
  }

  protected save(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const body = {
      name: v.name.trim(),
      birthYearFrom: v.birthYearFrom || null,
      birthYearTo: v.birthYearTo || null,
      description: v.description.trim() || null,
      active: v.active,
      sessions: v.sessions.map((s) => ({ day: s.day, start: s.start, end: s.end, venue: s.venue.trim() || null })),
    };
    const current = this.editing();
    this.run(
      current ? this.api.updateAcademyGroup(current.id, body) : this.api.createAcademyGroup(body),
      current ? 'Το τμήμα ενημερώθηκε.' : 'Το τμήμα προστέθηκε.',
      true,
    );
  }

  /** Ανεβαίνει / κατεβαίνει μία θέση· στέλνεται όλη η νέα σειρά. */
  protected move(i: number, step: -1 | 1): void {
    const ids = (this.groups.value() ?? []).map((g) => g.id);
    [ids[i], ids[i + step]] = [ids[i + step], ids[i]];
    this.run(this.api.reorderAcademyGroups(ids), 'Η σειρά αποθηκεύτηκε.', false);
  }

  protected remove(g: AcademyGroupAdmin): void {
    if (!confirm(`Διαγραφή του τμήματος «${g.name}» μαζί με τις ώρες του; Αν απλώς δεν λειτουργεί φέτος, μπορείς να το κάνεις ανενεργό.`)) return;
    this.run(this.api.deleteAcademyGroup(g.id), 'Το τμήμα διαγράφηκε.', this.editing()?.id === g.id);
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
        this.groups.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
