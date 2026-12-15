import { Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME } from '../core/config';
import { errorMessage } from '../core/format';

type State = 'checking' | 'invalid' | 'form';

/** Η σελίδα όπου οδηγεί ο σύνδεσμος του email: ορισμός νέου κωδικού. */
@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="hero">
      <img class="crest-img" [src]="teamLogo" alt="Σήμα ομάδας" width="88" height="91" />
      <h1>{{ teamName }}</h1>
    </div>

    @switch (state()) {
      @case ('checking') {
        <section class="sheet form" aria-busy="true">
          <h2>Νέος κωδικός</h2>
          <p class="intro" role="status">Έλεγχος συνδέσμου…</p>
        </section>
      }
      @case ('invalid') {
        <section class="sheet form" aria-labelledby="h-invalid">
          <h2 id="h-invalid">Ο σύνδεσμος δεν ισχύει</h2>
          <p class="error-box" role="alert">{{ error() || 'Ο σύνδεσμος δεν είναι έγκυρος ή έχει λήξει. Ζήτησε νέο.' }}</p>
          <p class="intro">Οι σύνδεσμοι ισχύουν για 30 λεπτά και μόνο για μία χρήση.</p>
          <a class="btn btn-primary center" routerLink="/forgot-password">Ζήτησε νέο σύνδεσμο</a>
          <p class="switch"><a routerLink="/login">Πίσω στη σύνδεση</a></p>
        </section>
      }
      @case ('form') {
        <form class="sheet form" [formGroup]="form" (ngSubmit)="submit()" aria-labelledby="h-reset">
          <h2 id="h-reset">Όρισε νέο κωδικό</h2>
          <div class="field">
            <label for="new">Νέος κωδικός</label>
            <input id="new" class="input" [type]="show() ? 'text' : 'password'" formControlName="password"
                   autocomplete="new-password" aria-describedby="pw-hint" />
            <span id="pw-hint" class="muted small">Τουλάχιστον 8 χαρακτήρες. Βοηθούν κεφαλαία, αριθμοί και σύμβολα.</span>
          </div>
          <div class="field">
            <label for="repeat">Επιβεβαίωση νέου κωδικού</label>
            <input id="repeat" class="input" [type]="show() ? 'text' : 'password'" formControlName="repeat" autocomplete="new-password" />
            @if (form.hasError('mismatch') && form.controls.repeat.dirty) {
              <span class="field-error">Οι δύο κωδικοί δεν είναι ίδιοι.</span>
            }
          </div>
          <label class="small">
            <input type="checkbox" [checked]="show()" (change)="show.set(!show())" /> Εμφάνιση κωδικών
          </label>
          @if (error()) {
            <p class="error-box" role="alert">{{ error() }}</p>
          }
          <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
            {{ busy() ? 'Αποθήκευση…' : 'Αλλαγή κωδικού' }}
          </button>
          <p class="switch"><a routerLink="/login">Άκυρο</a></p>
        </form>
      }
    }
  `,
  styleUrl: './auth-layout.scss',
})
export class ResetPassword {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly teamName = TEAM_NAME;
  protected readonly teamLogo = TEAM_LOGO;
  protected readonly state = signal<State>('checking');
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly show = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      repeat: ['', Validators.required],
    },
    { validators: sameValue },
  );

  /** Κρατιέται μόνο στη μνήμη: το βγάζουμε από τη γραμμή διευθύνσεων και το ιστορικό αμέσως. */
  private readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token') ?? '';

  constructor() {
    inject(Location).replaceState('/reset-password');
    if (!this.token) {
      this.state.set('invalid');
      return;
    }
    this.auth.verifyResetToken(this.token).subscribe({
      next: () => this.state.set('form'),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.state.set('invalid');
      },
    });
  }

  protected submit(): void {
    if (this.form.invalid || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.auth.resetPassword(this.token, this.form.getRawValue().password).subscribe({
      next: () => this.router.navigate(['/login'], { queryParams: { reset: 1 }, replaceUrl: true }),
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
        // Αν ο σύνδεσμος έληξε στο μεταξύ, δεν έχει νόημα να ξαναδοκιμάσει με τον ίδιο
        if (isInvalidLink(e)) this.state.set('invalid');
      },
    });
  }
}

function sameValue(group: AbstractControl): ValidationErrors | null {
  const { password, repeat } = group.value as { password: string; repeat: string };
  return repeat && password !== repeat ? { mismatch: true } : null;
}

function isInvalidLink(e: unknown): boolean {
  return e instanceof HttpErrorResponse && (e.error as { code?: string } | null)?.code === 'INVALID_RESET_LINK';
}
