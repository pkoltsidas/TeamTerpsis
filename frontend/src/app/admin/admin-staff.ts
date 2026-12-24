import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { STAFF_ROLES, StaffMember, StaffRole } from '../core/models';

/** Τεχνικό επιτελείο: προπονητής, γυμναστής, ιατρός. Φαίνονται στη σελίδα «Ρόστερ». */
@Component({
  selector: 'app-admin-staff',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία μέλους' : 'Νέο μέλος επιτελείου' }}</h2>
      <div class="row">
        <div class="field">
          <label for="sfn">Όνομα</label>
          <input id="sfn" class="input" formControlName="firstName" maxlength="60" />
        </div>
        <div class="field">
          <label for="sln">Επώνυμο</label>
          <input id="sln" class="input" formControlName="lastName" maxlength="60" />
        </div>
      </div>
      <div class="field">
        <label for="srole">Ρόλος</label>
        <select id="srole" class="input" formControlName="role">
          @for (r of roles; track r.value) { <option [ngValue]="r.value">{{ r.label }}</option> }
        </select>
      </div>
      <div class="field">
        <label for="sphoto">Φωτογραφία (σύνδεσμος https://, προαιρετικά)</label>
        <input id="sphoto" class="input" type="url" formControlName="photoUrl" placeholder="https://…" />
        @if (form.controls.photoUrl.invalid) { <span class="field-error">Πρέπει να ξεκινά με https://</span> }
      </div>
      <label class="check"><input type="checkbox" formControlName="active" /> Ενεργός (φαίνεται στη σελίδα «Ρόστερ»)</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Προσθήκη' }}
        </button>
        @if (editing()) { <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button> }
      </div>
    </form>

    <h2>Τεχνικό επιτελείο</h2>
    <div class="list">
      @for (s of staff.value() ?? []; track s.id) {
        <div class="list-row" [style.opacity]="s.active ? 1 : 0.6">
          <div class="info">
            <span class="name">{{ s.fullName }}</span>
            <span class="muted small">{{ s.roleLabel }}{{ s.active ? '' : ' · ανενεργός' }}</span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(s)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(s)" [attr.aria-label]="'Διαγραφή: ' + s.fullName">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν έχει προστεθεί κανείς ακόμα.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
  styles: `.field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }`,
})
export class AdminStaff {
  private readonly api = inject(AdminApi);

  protected readonly staff = httpResource<StaffMember[]>(() => URLS.adminStaff);
  protected readonly roles = STAFF_ROLES;
  protected readonly editing = signal<StaffMember | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(60)]],
    lastName: ['', [Validators.required, Validators.maxLength(60)]],
    role: ['HEAD_COACH' as StaffRole, Validators.required],
    photoUrl: ['', [Validators.maxLength(1000), Validators.pattern(/^https:\/\/.+/)]],
    active: [true],
  });

  protected edit(s: StaffMember): void {
    this.editing.set(s);
    this.form.setValue({ firstName: s.firstName, lastName: s.lastName, role: s.role, photoUrl: s.photoUrl ?? '', active: s.active });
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
      role: v.role,
      photoUrl: v.photoUrl.trim() || null,
      active: v.active,
    };
    const current = this.editing();
    this.run(
      current ? this.api.updateStaff(current.id, body) : this.api.createStaff(body),
      current ? 'Τα στοιχεία ενημερώθηκαν.' : 'Προστέθηκε στο επιτελείο.',
      true,
    );
  }

  protected remove(s: StaffMember): void {
    if (!confirm(`Διαγραφή του/της ${s.fullName}; Αν απλώς έφυγε, μπορείς να το κάνεις ανενεργό.`)) return;
    this.run(this.api.deleteStaff(s.id), 'Διαγράφηκε.', this.editing()?.id === s.id);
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
        this.staff.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
