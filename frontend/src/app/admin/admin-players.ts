import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { POSITIONS, Player, Position } from '../core/models';
import { AdminStaff } from './admin-staff';

@Component({
  selector: 'app-admin-players',
  imports: [ReactiveFormsModule, AdminStaff],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία παίκτη' : 'Νέος παίκτης' }}</h2>
      <div class="row">
        <div class="field">
          <label for="fn">Όνομα</label>
          <input id="fn" class="input" formControlName="firstName" />
        </div>
        <div class="field">
          <label for="ln">Επώνυμο</label>
          <input id="ln" class="input" formControlName="lastName" />
        </div>
      </div>
      <div class="row">
        <div class="field">
          <label for="pos">Θέση</label>
          <select id="pos" class="input" formControlName="position">
            @for (p of positions; track p.value) { <option [ngValue]="p.value">{{ p.label }}</option> }
          </select>
        </div>
        <div class="field" style="flex: 0 0 96px">
          <label for="no">Νούμερο</label>
          <input id="no" class="input" type="number" min="1" max="99" formControlName="shirtNumber" />
        </div>
      </div>
      <div class="row">
        <div class="field">
          <label for="bd">Ημερομηνία γέννησης (προαιρετικά)</label>
          <input id="bd" class="input" type="date" formControlName="birthDate" [max]="today" />
        </div>
      </div>
      <div class="field">
        <label for="bio">Λίγα λόγια για τον παίκτη (προαιρετικά)</label>
        <textarea id="bio" class="input" formControlName="bio" maxlength="1000" rows="3"></textarea>
      </div>
      <div class="field">
        <label for="photo">Φωτογραφία (σύνδεσμος, προαιρετικά)</label>
        <input id="photo" class="input" type="url" formControlName="photoUrl" placeholder="https://…" />
      </div>
      <label class="check"><input type="checkbox" formControlName="active" /> Ενεργός (φαίνεται στο ρόστερ)</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη παίκτη' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Παίκτες</h2>
    <div class="list">
      @for (p of players.value() ?? []; track p.id) {
        <div class="list-row" [style.opacity]="p.active ? 1 : 0.6">
          <span class="no">{{ p.shirtNumber ?? '–' }}</span>
          <div class="info">
            <span class="name">{{ p.fullName }}</span>
            <span class="muted small">{{ p.positionLabel }}{{ p.active ? '' : ' · ανενεργός' }}</span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(p)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(p)">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Το ρόστερ είναι άδειο.</p>
      }
    </div>

    <!-- Τεχνικό επιτελείο: στην ίδια καρτέλα με τους παίκτες -->
    <app-admin-staff class="staff-section" />
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .staff-section { margin-top: 16px; padding-top: 16px; border-top: 1px solid var(--line); }
    .no { width: 36px; height: 36px; flex-shrink: 0; border-radius: 10px; background: var(--brand); color: var(--accent); font-weight: 800; display: flex; align-items: center; justify-content: center; }
  `,
})
export class AdminPlayers {
  private readonly api = inject(AdminApi);

  protected readonly players = httpResource<Player[]>(() => URLS.adminPlayers);
  protected readonly positions = POSITIONS;
  protected readonly editing = signal<Player | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(60)]],
    lastName: ['', [Validators.required, Validators.maxLength(60)]],
    position: ['MIDFIELDER' as Position, Validators.required],
    shirtNumber: [null as number | null, [Validators.min(1), Validators.max(99)]],
    photoUrl: [''],
    active: [true],
    birthDate: [''],
    bio: ['', Validators.maxLength(1000)],
  });

  /** Για το max του πεδίου ημερομηνίας: «2026-12-11». */
  protected readonly today = new Date().toISOString().slice(0, 10);

  protected edit(p: Player): void {
    this.editing.set(p);
    this.form.setValue({
      firstName: p.firstName,
      lastName: p.lastName,
      position: p.position,
      shirtNumber: p.shirtNumber,
      photoUrl: p.photoUrl ?? '',
      active: p.active,
      birthDate: p.birthDate ?? '',
      bio: p.bio ?? '',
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
    const body = {
      firstName: v.firstName.trim(),
      lastName: v.lastName.trim(),
      position: v.position,
      shirtNumber: v.shirtNumber || null,
      photoUrl: v.photoUrl.trim() || null,
      active: v.active,
      birthDate: v.birthDate || null,
      bio: v.bio.trim() || null,
    };
    const current = this.editing();
    this.run(
      current ? this.api.updatePlayer(current.id, body) : this.api.createPlayer(body),
      current ? 'Ο παίκτης ενημερώθηκε.' : 'Ο παίκτης προστέθηκε.',
      true,
    );
  }

  protected remove(p: Player): void {
    if (!confirm(`Διαγραφή του ${p.fullName}; Αν απλώς έφυγε από την ομάδα, μπορείς να τον κάνεις ανενεργό.`)) return;
    this.run(this.api.deletePlayer(p.id), 'Ο παίκτης διαγράφηκε.', this.editing()?.id === p.id);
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
        this.players.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
