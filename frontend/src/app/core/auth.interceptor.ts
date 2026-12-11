import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { API_BASE } from './config';

/** Βάζει το token σε κάθε κλήση του API· αν ο server απαντήσει 401, αποσυνδέει τον χρήστη. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const isApi = req.url.startsWith(API_BASE);
  const isAuthCall = req.url.startsWith(`${API_BASE}/auth/`);

  const request =
    token && isApi && !isAuthCall ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(request).pipe(
    catchError((e: HttpErrorResponse) => {
      if (e.status === 401 && token && !isAuthCall) auth.logout();
      return throwError(() => e);
    }),
  );
};
