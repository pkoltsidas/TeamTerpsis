import { Component, inject, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/format';

/** Η φόρμα εγγραφής (μέσα στο παράθυρο σύνδεσης). Μετά την εγγραφή ο χρήστης είναι ήδη συνδεδεμένος. */
@Component({
  selector: 'app-register-form',
  imports: [ReactiveFormsModule],
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()">
      <h2 id="auth-dialog-title">Εγγραφή</h2>
      <div class="field">
        <label for="reg-fullName">Ονοματεπώνυμο</label>
        <input id="reg-fullName" class="input" formControlName="fullName" autocomplete="name" />
      </div>
      <div class="field">
        <label for="reg-email">Email</label>
        <input id="reg-email" class="input" type="email" formControlName="email" autocomplete="email" placeholder="onoma@email.gr" />
      </div>
      <div class="field">
        <label for="reg-password">Κωδικός</label>
        <input id="reg-password" class="input" type="password" formControlName="password" autocomplete="new-password" aria-describedby="reg-password-hint" />
        <span id="reg-password-hint" class="muted small">Τουλάχιστον 8 χαρακτήρες</span>
      </div>
      @if (error()) {
        <p class="error-box" role="alert">{{ error() }}</p>
      }
      <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
        {{ busy() ? 'Δημιουργία…' : 'Δημιουργία λογαριασμού' }}
      </button>
      <p class="switch">Έχεις ήδη λογαριασμό; <button type="button" class="link" (click)="switchMode.emit()">Σύνδεση</button></p>
    </form>
  `,
  styleUrl: './auth-form.scss',
})
export class RegisterForm {
  private readonly auth = inject(AuthService);

  /** Επιτυχής εγγραφή (και σύνδεση). */
  readonly done = output<void>();
  /** «Σύνδεση»: αλλάζει φόρμα χωρίς να κλείσει το παράθυρο. */
  readonly switchMode = output<void>();

  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    fullName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });

  protected submit(): void {
    if (this.form.invalid) return;
    const { fullName, email, password } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    this.auth.register(fullName.trim(), email.trim(), password).subscribe({
      next: () => this.done.emit(),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
