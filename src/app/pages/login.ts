import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { errorMessage } from '../core/format';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="hero">
      <img class="crest-img" [src]="teamLogo" alt="Σήμα ομάδας" width="110" height="114" />
      <h1>{{ teamName }}</h1>
      <p class="slogan">{{ teamSlogan }}</p>
      <p>Νέα, αγώνες και βαθμολογία σε ένα μέρος</p>
    </div>

    <form class="sheet form" [formGroup]="form" (ngSubmit)="submit()">
      <h2>Σύνδεση</h2>
      <div class="field">
        <label for="email">Email</label>
        <input id="email" class="input" type="email" formControlName="email" autocomplete="email" placeholder="onoma@email.gr" />
      </div>
      <div class="field">
        <label for="password">Κωδικός</label>
        <input id="password" class="input" type="password" formControlName="password" autocomplete="current-password" />
      </div>
      @if (error()) {
        <p class="error-box" role="alert">{{ error() }}</p>
      }
      <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
        {{ busy() ? 'Σύνδεση…' : 'Σύνδεση' }}
      </button>
      <p class="switch">Δεν έχεις λογαριασμό; <a routerLink="/register">Εγγραφή</a></p>
    </form>
  `,
  styleUrl: './auth-layout.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly teamName = TEAM_NAME;
  protected readonly teamSlogan = TEAM_SLOGAN;
  protected readonly teamLogo = TEAM_LOGO;
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected submit(): void {
    if (this.form.invalid) return;
    const { email, password } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    this.auth.login(email, password).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
