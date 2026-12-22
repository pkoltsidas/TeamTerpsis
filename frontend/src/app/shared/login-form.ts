import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/format';

/** Το κλείδωμα επιβάλλεται από τον server· εδώ το κρατάμε μόνο για να επιζεί η αντίστροφη μέτρηση στο refresh. */
const LOCK_KEY = 'team.loginLock';
const DEFAULT_LOCK_SECONDS = 300;

interface LoginLock {
  email: string;
  until: number; // epoch ms
}

/** Η φόρμα σύνδεσης (μέσα στο παράθυρο σύνδεσης). Τι γίνεται μετά την επιτυχία το αποφασίζει το παράθυρο. */
@Component({
  selector: 'app-login-form',
  imports: [ReactiveFormsModule],
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()">
      <h2 id="auth-dialog-title">Σύνδεση</h2>
      <div class="field">
        <label for="login-email">Email</label>
        <input id="login-email" class="input" type="email" formControlName="email" autocomplete="email" placeholder="onoma@email.gr" />
      </div>
      <div class="field">
        <label for="login-password">Κωδικός</label>
        <input
          id="login-password"
          class="input"
          type="password"
          formControlName="password"
          autocomplete="current-password"
          [attr.aria-describedby]="message() ? 'login-error' : null"
        />
      </div>
      <!-- Ανακοινώνεται μία φορά (όχι σε κάθε δευτερόλεπτο της μέτρησης) -->
      @if (message()) {
        <p id="login-error" class="error-box" role="alert">{{ message() }}</p>
      }
      <button class="btn btn-primary" type="submit" [disabled]="busy() || locked()">
        @if (busy()) {
          Σύνδεση…
        } @else if (locked()) {
          Δοκίμασε ξανά σε <span aria-hidden="true">{{ lockLabel() }}</span>
        } @else {
          Σύνδεση
        }
      </button>
      <p class="switch">Δεν έχεις λογαριασμό; <button type="button" class="link" (click)="switchMode.emit()">Εγγραφή</button></p>
    </form>
  `,
  styleUrl: './auth-form.scss',
})
export class LoginForm {
  private readonly auth = inject(AuthService);

  /** Επιτυχής σύνδεση. */
  readonly done = output<void>();
  /** «Εγγραφή»: αλλάζει φόρμα χωρίς να κλείσει το παράθυρο. */
  readonly switchMode = output<void>();

  protected readonly busy = signal(false);
  private readonly error = signal('');

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  private readonly email = toSignal(this.form.controls.email.valueChanges, { initialValue: '' });

  /** Ο server κλειδώνει ανά email: αν ο χρήστης γράψει άλλο email, το κουμπί ξαναενεργοποιείται. */
  private readonly lock = signal<LoginLock | null>(readLock());
  private readonly now = signal(Date.now());
  private readonly lockSeconds = computed(() => {
    const l = this.lock();
    if (!l || normalize(this.email()) !== l.email) return 0;
    return Math.max(0, Math.ceil((l.until - this.now()) / 1000));
  });
  protected readonly locked = computed(() => this.lockSeconds() > 0);
  protected readonly lockLabel = computed(() => {
    const s = this.lockSeconds();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });
  protected readonly message = computed(() =>
    this.locked() ? 'Πάρα πολλές αποτυχημένες προσπάθειες. Περίμενε λίγο και δοκίμασε ξανά.' : this.error(),
  );

  constructor() {
    // Αν υπάρχει κλείδωμα από πριν (refresh ή κλείσιμο του παραθύρου), ξαναγεμίζουμε το email για να φανεί η μέτρηση
    const saved = this.lock();
    if (saved) this.form.controls.email.setValue(saved.email);

    const timer = setInterval(() => {
      this.now.set(Date.now());
      const l = this.lock();
      if (l && l.until <= Date.now()) this.clearLock();
    }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected submit(): void {
    if (this.busy() || this.locked()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      const { email, password } = this.form.controls;
      this.error.set(
        email.hasError('required') || password.hasError('required')
          ? 'Συμπλήρωσε email και κωδικό.'
          : 'Το email δεν είναι έγκυρο.',
      );
      return;
    }
    const { email, password } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set('');
    this.auth.login(email, password).subscribe({
      next: () => {
        this.clearLock();
        this.done.emit();
      },
      error: (e: unknown) => {
        if (e instanceof HttpErrorResponse && e.status === 429) {
          this.setLock(email, retryAfterSeconds(e));
        }
        // Δεν αφήνουμε τον λάθος κωδικό στο πεδίο
        this.form.controls.password.reset();
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }

  private setLock(email: string, seconds: number): void {
    const l: LoginLock = { email: normalize(email), until: Date.now() + seconds * 1000 };
    this.now.set(Date.now());
    this.lock.set(l);
    try {
      sessionStorage.setItem(LOCK_KEY, JSON.stringify(l));
    } catch {
      /* αγνοείται */
    }
  }

  private clearLock(): void {
    if (this.lock() === null) return;
    this.lock.set(null);
    this.error.set('');
    try {
      sessionStorage.removeItem(LOCK_KEY);
    } catch {
      /* αγνοείται */
    }
  }
}

function normalize(email: string): string {
  return email.trim().toLowerCase();
}

/** Από το σώμα (retryAfterSeconds) ή από το header Retry-After· αλλιώς η προεπιλογή του server. */
function retryAfterSeconds(e: HttpErrorResponse): number {
  const fromBody = Number((e.error as { retryAfterSeconds?: unknown } | null)?.retryAfterSeconds);
  if (Number.isFinite(fromBody) && fromBody > 0) return fromBody;
  const fromHeader = Number(e.headers.get('Retry-After'));
  if (Number.isFinite(fromHeader) && fromHeader > 0) return fromHeader;
  return DEFAULT_LOCK_SECONDS;
}

function readLock(): LoginLock | null {
  try {
    const raw = sessionStorage.getItem(LOCK_KEY);
    if (!raw) return null;
    const l = JSON.parse(raw) as Partial<LoginLock>;
    if (typeof l.email !== 'string' || typeof l.until !== 'number' || l.until <= Date.now()) {
      sessionStorage.removeItem(LOCK_KEY);
      return null;
    }
    return { email: l.email, until: l.until };
  } catch {
    return null;
  }
}
