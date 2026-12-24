import { httpResource } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { AcademySettings } from '../core/models';

/** Τα κείμενα της σελίδας «Ακαδημία». Οι εγγραφές γίνονται σε άλλο σύστημα: εδώ μόνο ο σύνδεσμος. */
@Component({
  selector: 'app-admin-academy-settings',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>Ρυθμίσεις σελίδας</h2>
      <div class="field">
        <label for="aintro">Εισαγωγή (κείμενο κάτω από τον τίτλο)</label>
        <textarea id="aintro" class="input" formControlName="intro" maxlength="2000" rows="4"></textarea>
      </div>
      <div class="field">
        <label for="areg">Σύνδεσμος εγγραφών (https://, προαιρετικά)</label>
        <input id="areg" class="input" type="url" formControlName="registrationUrl" placeholder="https://…" />
        @if (form.controls.registrationUrl.invalid) { <span class="field-error">Πρέπει να ξεκινά με https://</span> }
      </div>
      <div class="row">
        <div class="field">
          <label for="aphone">Τηλέφωνο (προαιρετικά)</label>
          <input id="aphone" class="input" type="tel" formControlName="contactPhone" maxlength="40" />
        </div>
        <div class="field">
          <label for="aemail">Email (προαιρετικά)</label>
          <input id="aemail" class="input" type="email" formControlName="contactEmail" maxlength="120" />
        </div>
      </div>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy() || !settings.hasValue()">Αποθήκευση</button>
      </div>
    </form>
  `,
  styleUrl: './admin-page.scss',
  styles: `.field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }`,
})
export class AdminAcademySettings {
  private readonly api = inject(AdminApi);

  protected readonly settings = httpResource<AcademySettings>(() => URLS.adminAcademySettings);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    intro: ['', Validators.maxLength(2000)],
    registrationUrl: ['', [Validators.maxLength(500), Validators.pattern(/^https:\/\/.+/)]],
    contactPhone: ['', Validators.maxLength(40)],
    contactEmail: ['', [Validators.email, Validators.maxLength(120)]],
  });

  constructor() {
    // Όταν φορτώσουν οι αποθηκευμένες ρυθμίσεις, μπαίνουν στη φόρμα
    effect(() => {
      const s = this.settings.value();
      if (!s) return;
      this.form.setValue({
        intro: s.intro ?? '', registrationUrl: s.registrationUrl ?? '',
        contactPhone: s.contactPhone ?? '', contactEmail: s.contactEmail ?? '',
      });
    });
  }

  protected save(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    this.api
      .updateAcademySettings({
        intro: v.intro.trim() || null,
        registrationUrl: v.registrationUrl.trim() || null,
        contactPhone: v.contactPhone.trim() || null,
        contactEmail: v.contactEmail.trim() || null,
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.done.set('Οι ρυθμίσεις αποθηκεύτηκαν.');
        },
        error: (e) => {
          this.busy.set(false);
          this.error.set(errorMessage(e));
        },
      });
  }
}
