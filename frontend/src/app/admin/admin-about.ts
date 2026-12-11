import { NgTemplateOutlet } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { FormArray, FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, posted } from '../core/format';
import { About, AboutRequest } from '../core/models';

/** Επεξεργασία της σελίδας «Η Ομάδα». Αποθηκεύεται ολόκληρη μαζί. */
@Component({
  selector: 'app-admin-about',
  imports: [ReactiveFormsModule, RouterLink, NgTemplateOutlet],
  template: `
    @if (page.error()) {
      <p class="error-box" role="alert">Δεν φορτώθηκε η σελίδα.</p>
    } @else if (!loaded()) {
      <div class="skeleton" style="min-height: 400px"></div>
    } @else {
      <form class="form" [formGroup]="form" (ngSubmit)="save()">
        <div class="card intro">
          <p class="muted small">
            @if (page.value()?.updatedAt; as at) { Τελευταία αλλαγή: {{ posted(at) }}. } @else { Δείχνει ακόμα τα αρχικά κείμενα. }
            Ό,τι γράφει «[Συμπλήρωσε…]» είναι θέση για στοιχεία της ομάδας.
          </p>
          <a routerLink="/about">Δες τη σελίδα →</a>
        </div>

        <!-- ---------- Στοιχεία ---------- -->
        <section class="card form" formArrayName="facts" aria-labelledby="h-facts">
          <h2 id="h-facts">Γρήγορα στοιχεία <span class="muted small">(έως 8)</span></h2>
          @for (g of facts.controls; track g; let i = $index, first = $first, last = $last) {
            <fieldset class="item" [formGroupName]="i">
              <legend class="sr-only">Στοιχείο {{ i + 1 }}</legend>
              <div class="row">
                <div class="field"><label [for]="'fl' + i">Τίτλος</label><input [id]="'fl' + i" class="input" formControlName="label" maxlength="40" /></div>
                <div class="field"><label [for]="'fv' + i">Τιμή</label><input [id]="'fv' + i" class="input" formControlName="value" maxlength="100" /></div>
              </div>
              <ng-container *ngTemplateOutlet="tools; context: { arr: facts, i, first, last }" />
            </fieldset>
          }
          @if (facts.length < 8) {
            <button class="btn btn-ghost btn-small add" type="button" (click)="facts.push(fact())">+ Στοιχείο</button>
          }
        </section>

        <!-- ---------- Ποιοι είμαστε ---------- -->
        <section class="card form" formArrayName="intro" aria-labelledby="h-intro">
          <h2 id="h-intro">Ποιοι είμαστε <span class="muted small">(παράγραφοι)</span></h2>
          @for (c of intro.controls; track c; let i = $index, first = $first, last = $last) {
            <div class="item">
              <div class="field">
                <label [for]="'in' + i">Παράγραφος {{ i + 1 }}</label>
                <textarea [id]="'in' + i" class="input" [formControlName]="i" maxlength="2000"></textarea>
              </div>
              <ng-container *ngTemplateOutlet="tools; context: { arr: intro, i, first, last }" />
            </div>
          }
          @if (intro.length < 10) {
            <button class="btn btn-ghost btn-small add" type="button" (click)="intro.push(paragraph())">+ Παράγραφος</button>
          }
        </section>

        <!-- ---------- Αξίες ---------- -->
        <section class="card form" formArrayName="values" aria-labelledby="h-values">
          <h2 id="h-values">Τι πιστεύουμε</h2>
          @for (g of values.controls; track g; let i = $index, first = $first, last = $last) {
            <fieldset class="item" [formGroupName]="i">
              <legend class="sr-only">Αξία {{ i + 1 }}</legend>
              <div class="field"><label [for]="'vt' + i">Τίτλος</label><input [id]="'vt' + i" class="input" formControlName="title" maxlength="60" /></div>
              <div class="field"><label [for]="'vx' + i">Κείμενο</label><input [id]="'vx' + i" class="input" formControlName="text" maxlength="500" /></div>
              <ng-container *ngTemplateOutlet="tools; context: { arr: values, i, first, last }" />
            </fieldset>
          }
          @if (values.length < 12) {
            <button class="btn btn-ghost btn-small add" type="button" (click)="values.push(value())">+ Αξία</button>
          }
        </section>

        <!-- ---------- Ιστορία ---------- -->
        <section class="card form" formArrayName="history" aria-labelledby="h-history">
          <h2 id="h-history">Η ιστορία μας <span class="muted small">(με χρονολογική σειρά)</span></h2>
          @for (g of history.controls; track g; let i = $index, first = $first, last = $last) {
            <fieldset class="item" [formGroupName]="i">
              <legend class="sr-only">Γεγονός {{ i + 1 }}</legend>
              <div class="row">
                <div class="field year"><label [for]="'hy' + i">Έτος</label><input [id]="'hy' + i" class="input" formControlName="year" maxlength="20" /></div>
                <div class="field"><label [for]="'ht' + i">Τίτλος</label><input [id]="'ht' + i" class="input" formControlName="title" maxlength="150" /></div>
              </div>
              <div class="field"><label [for]="'hx' + i">Κείμενο</label><textarea [id]="'hx' + i" class="input short" formControlName="text" maxlength="1000"></textarea></div>
              <ng-container *ngTemplateOutlet="tools; context: { arr: history, i, first, last }" />
            </fieldset>
          }
          @if (history.length < 50) {
            <button class="btn btn-ghost btn-small add" type="button" (click)="history.push(event())">+ Γεγονός</button>
          }
        </section>

        <!-- ---------- Επικοινωνία ---------- -->
        <section class="card form" formGroupName="contact" aria-labelledby="h-contact">
          <h2 id="h-contact">Επικοινωνία <span class="muted small">(ό,τι μείνει κενό δεν εμφανίζεται)</span></h2>
          <div class="row">
            <div class="field">
              <label for="cp">Τηλέφωνο</label>
              <input id="cp" class="input" type="tel" formControlName="phone" maxlength="30" placeholder="210 123 4567" />
              @if (contact.controls.phone.invalid) { <span class="field-error">Μόνο αριθμοί, κενά, +, - και παρενθέσεις.</span> }
            </div>
            <div class="field">
              <label for="ce">Email</label>
              <input id="ce" class="input" type="email" formControlName="email" maxlength="200" placeholder="info@omada.gr" />
              @if (contact.controls.email.invalid) { <span class="field-error">Μη έγκυρο email.</span> }
            </div>
          </div>
          <div class="field">
            <label for="cs">Οδός και αριθμός</label>
            <input id="cs" class="input" formControlName="street" maxlength="150" placeholder="π.χ. Ηλέκτρας 5" />
          </div>
          <div class="row">
            <div class="field tk"><label for="cz">Τ.Κ.</label><input id="cz" class="input" formControlName="postalCode" maxlength="10" inputmode="numeric" /></div>
            <div class="field"><label for="cc">Περιοχή / Πόλη</label><input id="cc" class="input" formControlName="city" maxlength="100" /></div>
          </div>
          <div class="row">
            <div class="field">
              <label for="cf">Facebook (σύνδεσμος)</label>
              <input id="cf" class="input" type="url" formControlName="facebookUrl" maxlength="300" placeholder="https://facebook.com/…" />
              @if (contact.controls.facebookUrl.invalid) { <span class="field-error">Πρέπει να ξεκινά με https://</span> }
            </div>
            <div class="field">
              <label for="ci">Instagram (σύνδεσμος)</label>
              <input id="ci" class="input" type="url" formControlName="instagramUrl" maxlength="300" placeholder="https://instagram.com/…" />
              @if (contact.controls.instagramUrl.invalid) { <span class="field-error">Πρέπει να ξεκινά με https://</span> }
            </div>
          </div>
        </section>

        <div class="card form sticky-save">
          @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
          @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
          @if (form.invalid) { <p class="muted small">Διόρθωσε τα πεδία που λείπουν ή είναι λάθος (τίτλοι, έτη, τιμές, επικοινωνία) για να αποθηκευτεί.</p> }
          <div class="form-actions">
            <button class="btn btn-primary" type="submit" [disabled]="form.invalid || form.pristine || busy()">Αποθήκευση σελίδας</button>
            <button class="btn btn-ghost" type="button" (click)="reset()" [disabled]="form.pristine || busy()">Αναίρεση αλλαγών</button>
          </div>
        </div>
      </form>
    }

    <!-- Κουμπιά κάθε στοιχείου: πάνω, κάτω, διαγραφή -->
    <ng-template #tools let-arr="arr" let-i="i" let-first="first" let-last="last">
      <div class="tools">
        <button class="btn btn-ghost btn-small" type="button" (click)="move(arr, i, -1)" [disabled]="first" aria-label="Μετακίνηση πάνω">↑</button>
        <button class="btn btn-ghost btn-small" type="button" (click)="move(arr, i, 1)" [disabled]="last" aria-label="Μετακίνηση κάτω">↓</button>
        <button class="btn btn-danger btn-small" type="button" (click)="removeAt(arr, i)">Αφαίρεση</button>
      </div>
    </ng-template>
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .intro { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
    .intro a { font-weight: 700; font-size: 14px; }
    fieldset { border: 0; margin: 0; padding: 0; min-width: 0; }
    .item { display: flex; flex-direction: column; gap: 10px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
    .tk { max-width: 120px; }
    .field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }
    .tools { display: flex; gap: 6px; justify-content: flex-end; }
    .year { max-width: 130px; }
    .short { min-height: 80px; }
    .add { align-self: flex-start; }
    .sticky-save { position: sticky; bottom: 12px; box-shadow: 0 8px 24px rgba(7, 42, 99, 0.18); }
  `,
})
export class AdminAbout {
  private readonly api = inject(AdminApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly page = httpResource<About>(() => URLS.about);
  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  protected readonly posted = posted;

  protected readonly form = this.fb.group({
    facts: this.fb.array<FormGroup>([]),
    intro: this.fb.array<ReturnType<AdminAbout['paragraph']>>([]),
    values: this.fb.array<FormGroup>([]),
    history: this.fb.array<FormGroup>([]),
    contact: this.fb.group({
      phone: ['', [Validators.maxLength(30), Validators.pattern(/^[+0-9 ()-]{5,30}$/)]],
      email: ['', [Validators.maxLength(200), Validators.email]],
      street: ['', Validators.maxLength(150)],
      postalCode: ['', Validators.maxLength(10)],
      city: ['', Validators.maxLength(100)],
      facebookUrl: ['', [Validators.maxLength(300), Validators.pattern(/^https:\/\/.+/)]],
      instagramUrl: ['', [Validators.maxLength(300), Validators.pattern(/^https:\/\/.+/)]],
    }),
  });

  protected get facts() { return this.form.controls.facts; }
  protected get intro() { return this.form.controls.intro; }
  protected get values() { return this.form.controls.values; }
  protected get history() { return this.form.controls.history; }
  protected get contact() { return this.form.controls.contact; }

  constructor() {
    // Γεμίζει τη φόρμα μία φορά, μόλις φορτωθεί η σελίδα.
    effect(() => {
      const a = this.page.value();
      if (a && !this.loaded()) {
        this.fill(a);
        this.loaded.set(true);
      }
    });
  }

  // ---------- Νέα στοιχεία ----------

  protected fact(label = '', value = '') {
    return this.fb.group({ label: [label, [Validators.required, Validators.maxLength(40)]], value: [value, [Validators.required, Validators.maxLength(100)]] });
  }
  protected paragraph(text = '') {
    return this.fb.control(text, [Validators.required, Validators.maxLength(2000)]);
  }
  protected value(title = '', text = '') {
    return this.fb.group({ title: [title, [Validators.required, Validators.maxLength(60)]], text: [text, Validators.maxLength(500)] });
  }
  protected event(year = '', title = '', text = '') {
    return this.fb.group({
      year: [year, [Validators.required, Validators.maxLength(20)]],
      title: [title, [Validators.required, Validators.maxLength(150)]],
      text: [text, Validators.maxLength(1000)],
    });
  }

  // ---------- Ενέργειες ----------

  protected move(arr: FormArray, i: number, step: number): void {
    const c = arr.at(i);
    arr.removeAt(i);
    arr.insert(i + step, c);
    this.form.markAsDirty();
  }

  protected removeAt(arr: FormArray, i: number): void {
    arr.removeAt(i);
    this.form.markAsDirty();
  }

  protected reset(): void {
    const a = this.page.value();
    if (a) this.fill(a);
    this.done.set('');
    this.error.set('');
  }

  protected save(): void {
    if (this.form.invalid) return;
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    this.api.updateAbout(this.form.getRawValue() as AboutRequest).subscribe({
      next: (a) => {
        this.page.set(a);
        this.fill(a);
        this.busy.set(false);
        this.done.set('Η σελίδα αποθηκεύτηκε.');
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }

  private fill(a: About): void {
    this.facts.clear();
    a.facts.forEach((f) => this.facts.push(this.fact(f.label, f.value)));
    this.intro.clear();
    a.intro.forEach((p) => this.intro.push(this.paragraph(p)));
    this.values.clear();
    a.values.forEach((v) => this.values.push(this.value(v.title, v.text)));
    this.history.clear();
    a.history.forEach((h) => this.history.push(this.event(h.year, h.title, h.text)));
    this.contact.reset(a.contact);
    this.form.markAsPristine();
  }
}
