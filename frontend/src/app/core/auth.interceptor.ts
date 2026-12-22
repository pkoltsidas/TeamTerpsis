import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthDialogService } from './auth-dialog.service';
import { AuthService } from './auth.service';
import { API_BASE } from './config';

/**
 * Βάζει το token σε κάθε κλήση του API. Αν ο server απαντήσει 401 ενώ στείλαμε token, η σύνδεση έληξε:
 * αποσύνδεση και παράθυρο σύνδεσης, που μετά φέρνει τον χρήστη πίσω στη σελίδα που ήταν.
 * (Τα δημόσια endpoints δεν δίνουν 401 σε ληγμένο token: απαντούν σαν σε επισκέπτη.)
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const dialog = inject(AuthDialogService);
  const router = inject(Router);
  const token = auth.token();
  const isApi = req.url.startsWith(API_BASE);
  const isAuthCall = req.url.startsWith(`${API_BASE}/auth/`);

  const request =
    token && isApi && !isAuthCall ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(request).pipe(
    catchError((e: HttpErrorResponse) => {
      // Μόνο μία φορά, αν έρθουν πολλά 401 μαζί (το token έχει ήδη σβηστεί από το πρώτο)
      if (e.status === 401 && token && !isAuthCall && auth.token() === token) {
        const returnUrl = router.url;
        auth.logout();
        dialog.open('login', returnUrl, 'Η σύνδεσή σου έληξε. Συνδέσου ξανά.');
      }
      return throwError(() => e);
    }),
  );
};
