import { Injectable, signal } from '@angular/core';

export type AuthMode = 'login' | 'register';

/**
 * Το παράθυρο σύνδεσης / εγγραφής (shared/auth-dialog.ts) πάνω από τη σελίδα.
 * Το ανοίγει όποιος χρειάζεται σύνδεση: το κουμπί «Σύνδεση», το authGuard, το auth.interceptor (401).
 */
@Injectable({ providedIn: 'root' })
export class AuthDialogService {
  /** null = κλειστό. */
  readonly mode = signal<AuthMode | null>(null);
  /** Πού πάει ο χρήστης μετά τη σύνδεση· null = μένει στη σελίδα που ήταν. */
  readonly returnUrl = signal<string | null>(null);
  /** Μήνυμα πάνω από τη φόρμα, π.χ. «Η σύνδεσή σου έληξε. Συνδέσου ξανά.» */
  readonly notice = signal('');

  open(mode: AuthMode, returnUrl: string | null = null, notice = ''): void {
    this.returnUrl.set(returnUrl);
    this.notice.set(notice);
    this.mode.set(mode);
  }

  close(): void {
    this.mode.set(null);
    this.returnUrl.set(null);
    this.notice.set('');
  }

  /** Σύνδεση ↔ εγγραφή χωρίς να κλείσει το παράθυρο (το returnUrl μένει). */
  switchTo(mode: AuthMode): void {
    this.notice.set('');
    this.mode.set(mode);
  }
}
