import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { errorMessage } from '../core/format';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="hero">
      <img class="crest-img" [src]="teamLogo" alt="Σήμα ομάδας" width="88" height="91" />
      <h1>{{ teamName }}</h1>
      <p class="slogan">{{ teamSlogan }}</p>
      <p>Φτιάξε λογαριασμό για να βλέπεις νέα, αγώνες και βαθμολογία.</p>
    </div>

    <form class="sheet form" [formGroup]="form" (ngSubmit)="submit()">
      <h2>Εγγραφή</h2>
      <div class="field">
        <label for="fullName">Ονοματεπώνυμο</label>
        <input id="fullName" class="input" formControlName="fullName" autocomplete="name" />
      </div>
      <div class="field">
        <label for="email">Email</label>
        <input id="email" class="input" type="email" formControlName="email" autocomplete="email" placeholder="onoma@email.gr" />
      </div>
      <div class="field">
        <label for="password">Κωδικός</label>
        <input id="password" class="input" type="password" formControlName="password" autocomplete="new-password" />
        <span class="muted small">Τουλάχιστον 8 χαρακτήρες</span>
      </div>
      @if (error()) {
        <p class="error-box" role="alert">{{ error() }}</p>
      }
      <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
        {{ busy() ? 'Δημιουργία…' : 'Δημιουργία λογαριασμού' }}
      </button>
      <p class="switch">Έχεις ήδη λογαριασμό; <a routerLink="/login">Σύνδεση</a></p>
    </form>
  `,
  styleUrl: './auth-layout.scss',
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly teamName = TEAM_NAME;
  protected readonly teamSlogan = TEAM_SLOGAN;
  protected readonly teamLogo = TEAM_LOGO;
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
      next: () => this.router.navigateByUrl('/'),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
