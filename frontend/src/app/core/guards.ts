import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthDialogService, AuthMode } from './auth-dialog.service';
import { AuthService } from './auth.service';

/**
 * Μόνο για συνδεδεμένους (λογαριασμός, πληρωμή, admin). Αλλιώς ανοίγει το παράθυρο σύνδεσης,
 * και μετά τη σύνδεση ο χρήστης πάει στη σελίδα που ζήτησε.
 * Αν ήδη βλέπει μια σελίδα μένει εκεί· αν όχι (π.χ. άνοιξε κατευθείαν το /account από σύνδεσμο), πάει στην αρχική.
 */
export const authGuard: CanActivateFn = (_route, state) => {
  if (inject(AuthService).isLoggedIn()) return true;
  const router = inject(Router);
  inject(AuthDialogService).open('login', state.url);
  return router.navigated ? false : router.createUrlTree(['/']);
};

/** Μόνο για τον admin· αλλιώς στην αρχική. */
export const adminGuard: CanActivateFn = () =>
  inject(AuthService).isAdmin() || inject(Router).createUrlTree(['/']);

/**
 * /login και /register δεν είναι πια σελίδες (παλιοί σύνδεσμοι, σελιδοδείκτες):
 * αρχική με ανοιχτό το αντίστοιχο παράθυρο. Αν είσαι ήδη μέσα, απλώς αρχική.
 */
export const authDialogGuard =
  (mode: AuthMode): CanActivateFn =>
  () => {
    if (!inject(AuthService).isLoggedIn()) inject(AuthDialogService).open(mode);
    return inject(Router).createUrlTree(['/']);
  };
