import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME } from '../core/config';
import { errorMessage } from '../core/format';

/** Ζητάει σύνδεσμο αλλαγής κωδικού στο email. */
@Component({
  selector: 'app-forgot-password',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="hero">
      <img class="crest-img" [src]="teamLogo" alt="Σήμα ομάδας" width="88" height="91" />
      <h1>{{ teamName }}</h1>
    </div>

    @if (sentTo(); as email) {
      <section class="sheet form" aria-labelledby="h-sent">
        <h2 id="h-sent">Έλεγξε το email σου</h2>
        <p class="success-box" role="status">
          Αν υπάρχει λογαριασμός με το <strong>{{ email }}</strong>, θα λάβεις σε λίγο email με σύνδεσμο για νέο κωδικό.
        </p>
        <p class="intro">
          Ο σύνδεσμος ισχύει για 30 λεπτά. Αν δεν το βρίσκεις, κοίτα και στα ανεπιθύμητα (spam).
        </p>
        <button class="btn btn-ghost" type="button" (click)="sentTo.set(null)">Δεν ήρθε; Στείλε ξανά</button>
        <p class="switch"><a routerLink="/login">Πίσω στη σύνδεση</a></p>
      </section>
    } @else {
      <form class="sheet form" [formGroup]="form" (ngSubmit)="submit()" aria-labelledby="h-forgot">
        <h2 id="h-forgot">Ξέχασες τον κωδικό;</h2>
        <p class="intro">Γράψε το email του λογαριασμού σου και θα σου στείλουμε σύνδεσμο για να ορίσεις νέο κωδικό.</p>
        <div class="field">
          <label for="email">Email</label>
          <input id="email" class="input" type="email" formControlName="email" autocomplete="email" placeholder="onoma@email.gr" />
        </div>
        @if (error()) {
          <p class="error-box" role="alert">{{ error() }}</p>
        }
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ busy() ? 'Αποστολή…' : 'Στείλε μου σύνδεσμο' }}
        </button>
        <p class="switch"><a routerLink="/login">Πίσω στη σύνδεση</a></p>
      </form>
    }
  `,
  styleUrl: './auth-layout.scss',
})
export class ForgotPassword {
  private readonly auth = inject(AuthService);

  protected readonly teamName = TEAM_NAME;
  protected readonly teamLogo = TEAM_LOGO;
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly sentTo = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    // Συμπληρώνεται από τη σύνδεση ή από τον λογαριασμό, αν το ξέρουμε
    email: [
      inject(ActivatedRoute).snapshot.queryParamMap.get('email') ?? this.auth.user()?.email ?? '',
      [Validators.required, Validators.email],
    ],
  });

  protected submit(): void {
    if (this.form.invalid || this.busy()) return;
    const email = this.form.getRawValue().email.trim();
    this.busy.set(true);
    this.error.set('');
    this.auth.forgotPassword(email).subscribe({
      next: () => {
        this.sentTo.set(email);
        this.busy.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
