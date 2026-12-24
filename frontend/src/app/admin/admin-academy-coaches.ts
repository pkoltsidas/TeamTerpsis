import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { AcademyCoachAdmin, AcademyGroupAdmin } from '../core/models';

/** Προπονητές της ακαδημίας και τα τμήματα που αναλαμβάνουν. */
@Component({
  selector: 'app-admin-academy-coaches',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία προπονητή' : 'Νέος προπονητής' }}</h2>
      <div class="row">
        <div class="field">
          <label for="cfn">Όνομα</label>
          <input id="cfn" class="input" formControlName="firstName" maxlength="60" />
        </div>
        <div class="field">
          <label for="cln">Επώνυμο</label>
          <input id="cln" class="input" formControlName="lastName" maxlength="60" />
        </div>
      </div>
      <div class="row">
        <div class="field">
          <label for="crole">Ρόλος (π.χ. Υπεύθυνος ακαδημίας)</label>
          <input id="crole" class="input" formControlName="role" maxlength="80" />
        </div>
        <div class="field" style="flex: 0 0 96px">
          <label for="csort">Σειρά</label>
          <input id="csort" class="input" type="number" min="0" formControlName="sortOrder" />
        </div>
      </div>
      <div class="field">
        <label for="cphoto">Φωτογραφία (σύνδεσμος https://, προαιρετικά)</label>
        <input id="cphoto" class="input" type="url" formControlName="photoUrl" placeholder="https://…" />
        @if (form.controls.photoUrl.invalid) { <span class="field-error">Πρέπει να ξεκινά με https://</span> }
      </div>
      <fieldset class="groups">
        <legend>Τμήματα που αναλαμβάνει</legend>
        @for (g of groups.value() ?? []; track g.id) {
          <label class="check"><input type="checkbox" [checked]="picked().has(g.id)" (change)="toggle(g.id)" /> {{ g.name }}</label>
        } @empty {
          <p class="muted small">Δεν υπάρχουν τμήματα ακόμα.</p>
        }
      </fieldset>
      <label class="check"><input type="checkbox" formControlName="active" /> Ενεργός (φαίνεται στη σελίδα «Ακαδημία»)</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Προπονητές</h2>
    <div class="list">
      @for (c of coaches.value() ?? []; track c.id) {
        <div class="list-row" [style.opacity]="c.active ? 1 : 0.6">
          <div class="info">
            <span class="name">{{ c.fullName }}</span>
            <span class="muted small">{{ meta(c) }}{{ c.active ? '' : ' · ανενεργός' }}</span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(c)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(c)" [attr.aria-label]="'Διαγραφή: ' + c.fullName">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν έχει προστεθεί κανείς ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }
    .groups { border: 1px solid var(--line); border-radius: 12px; padding: 8px 12px; margin: 0; display: flex; flex-wrap: wrap; gap: 0 18px; }
    legend { font-size: 14px; font-weight: 600; color: var(--ink-2); padding: 0 4px; }
  `,
})
export class AdminAcademyCoaches {
  private readonly api = inject(AdminApi);

  protected readonly coaches = httpResource<AcademyCoachAdmin[]>(() => URLS.adminAcademyCoaches);
  protected readonly groups = httpResource<AcademyGroupAdmin[]>(() => URLS.adminAcademyGroups);
  protected readonly editing = signal<AcademyCoachAdmin | null>(null);
  /** Τα τμήματα που έχουν τσεκαριστεί. */
  protected readonly picked = signal(new Set<string>());
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(60)]],
    lastName: ['', [Validators.required, Validators.maxLength(60)]],
    role: ['', Validators.maxLength(80)],
    photoUrl: ['', [Validators.maxLength(1000), Validators.pattern(/^https:\/\/.+/)]],
    sortOrder: [0, Validators.min(0)],
    active: [true],
  });

  /** «Υπεύθυνος ακαδημίας · Κ10, Κ12» */
  protected meta(c: AcademyCoachAdmin): string {
    return [c.role, c.groupNames.join(', ')].filter((x) => !!x).join(' · ');
  }

  protected toggle(id: string): void {
    this.picked.update((s) => {
      const next = new Set(s);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  protected edit(c: AcademyCoachAdmin): void {
    this.editing.set(c);
    this.form.setValue({
      firstName: c.firstName, lastName: c.lastName, role: c.role ?? '', photoUrl: c.photoUrl ?? '',
      sortOrder: c.sortOrder, active: c.active,
    });
    this.picked.set(new Set(c.groupIds));
    this.done.set('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected cancel(): void {
    this.editing.set(null);
    this.picked.set(new Set());
    this.form.reset();
  }

  protected save(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const body = {
      firstName: v.firstName.trim(),
      lastName: v.lastName.trim(),
      role: v.role.trim() || null,
      photoUrl: v.photoUrl.trim() || null,
      groupIds: [...this.picked()],
      sortOrder: v.sortOrder ?? 0,
      active: v.active,
    };
    const current = this.editing();
    this.run(
      current ? this.api.updateAcademyCoach(current.id, body) : this.api.createAcademyCoach(body),
      current ? 'Τα στοιχεία ενημερώθηκαν.' : 'Ο προπονητής προστέθηκε.',
      true,
    );
  }

  protected remove(c: AcademyCoachAdmin): void {
    if (!confirm(`Διαγραφή του/της ${c.fullName}; Αν απλώς έφυγε, μπορείς να το κάνεις ανενεργό.`)) return;
    this.run(this.api.deleteAcademyCoach(c.id), 'Διαγράφηκε.', this.editing()?.id === c.id);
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
        this.coaches.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
