import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { Team } from '../core/models';
import { Crest } from '../shared/crest';

@Component({
  selector: 'app-admin-teams',
  imports: [ReactiveFormsModule, Crest],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία ομάδας' : 'Νέα ομάδα' }}</h2>
      <div class="field">
        <label for="name">Όνομα</label>
        <input id="name" class="input" formControlName="name" maxlength="100" />
      </div>
      <div class="field">
        <label for="logo">Σήμα (σύνδεσμος, προαιρετικά)</label>
        <input id="logo" class="input" type="url" formControlName="logoUrl" placeholder="https://…" />
      </div>
      <label class="check"><input type="checkbox" formControlName="ourTeam" /> Αυτή είναι η δική μας ομάδα</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη ομάδας' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Ομάδες της κατηγορίας</h2>
    <div class="list">
      @for (t of teams.value() ?? []; track t.id) {
        <div class="list-row">
          <app-crest [team]="t" [size]="36" />
          <div class="info">
            <span class="name">{{ t.name }}</span>
            @if (t.ourTeam) { <span class="muted small">Η δική μας ομάδα</span> }
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(t)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(t)">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν ομάδες. Ξεκίνα από τη δική σας.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
})
export class AdminTeams {
  private readonly api = inject(AdminApi);

  protected readonly teams = httpResource<Team[]>(() => URLS.teams);
  protected readonly editing = signal<Team | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    logoUrl: [''],
    ourTeam: [false],
  });

  protected edit(t: Team): void {
    this.editing.set(t);
    this.form.setValue({ name: t.name, logoUrl: t.logoUrl ?? '', ourTeam: t.ourTeam });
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
    const body = { name: v.name.trim(), logoUrl: v.logoUrl.trim() || null, ourTeam: v.ourTeam };
    const current = this.editing();
    this.run(
      current ? this.api.updateTeam(current.id, body) : this.api.createTeam(body),
      current ? 'Η ομάδα ενημερώθηκε.' : 'Η ομάδα προστέθηκε.',
      true,
    );
  }

  protected remove(t: Team): void {
    if (!confirm(`Διαγραφή της ομάδας «${t.name}»;`)) return;
    this.run(this.api.deleteTeam(t.id), 'Η ομάδα διαγράφηκε.', this.editing()?.id === t.id);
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
        this.teams.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
