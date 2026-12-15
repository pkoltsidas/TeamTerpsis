import { HttpEvent, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, catchError, concat, filter, of, tap } from 'rxjs';
import { AuthService } from './auth.service';
import { API_BASE } from './config';

/** Πόσες διαφορετικές απαντήσεις κρατάμε (οι παλιότερες φεύγουν πρώτες). */
const MAX_ENTRIES = 100;

/**
 * Οι τελευταίες απαντήσεις του API, στη μνήμη (χάνονται με ανανέωση της σελίδας).
 * Ανήκουν σε έναν χρήστη: αν αλλάξει το token (σύνδεση / αποσύνδεση) αδειάζουν.
 */
@Injectable({ providedIn: 'root' })
export class ResponseCache {
  private readonly entries = new Map<string, HttpResponse<unknown>>();
  private owner: string | null = null;

  get(key: string, owner: string | null): HttpResponse<unknown> | undefined {
    if (owner !== this.owner) {
      this.clear();
      this.owner = owner;
    }
    return this.entries.get(key);
  }

  set(key: string, response: HttpResponse<unknown>): void {
    this.entries.delete(key);
    this.entries.set(key, response);
    if (this.entries.size > MAX_ENTRIES) this.entries.delete(this.entries.keys().next().value!);
  }

  clear(): void {
    this.entries.clear();
  }
}

/**
 * «Stale-while-revalidate» για τις αναγνώσεις του API:
 * αν έχουμε ήδη την απάντηση, τη δίνουμε αμέσως (χωρίς σκελετό) και ταυτόχρονα ρωτάμε τον server·
 * αν η νέα απάντηση διαφέρει, ενημερώνεται η σελίδα. Το httpResource δέχεται και τις δύο απαντήσεις.
 * Κάθε αλλαγή (POST/PUT/DELETE) αδειάζει την προσωρινή μνήμη, ώστε να μη φανούν παλιά δεδομένα μετά από επεξεργασία.
 *
 * Μπαίνει ΠΡΙΝ το authInterceptor: έτσι ένα 401 περνάει πρώτα από εκεί (αποσύνδεση) και μετά από εδώ.
 */
export const cacheInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(API_BASE) || req.url.startsWith(`${API_BASE}/auth/`)) return next(req);

  const cache = inject(ResponseCache);

  if (req.method !== 'GET') {
    return next(req).pipe(tap({ next: (e) => e instanceof HttpResponse && cache.clear(), error: () => cache.clear() }));
  }
  // Ο χρήστης (/me) διαβάζεται πάντα από τον server· το ίδιο και ό,τι δεν είναι JSON.
  const isMe = req.url === `${API_BASE}/me` || req.url.startsWith(`${API_BASE}/me/`);
  if (isMe || req.responseType !== 'json') return next(req);

  const key = req.urlWithParams;
  const cached = cache.get(key, inject(AuthService).token());

  const network = next(req).pipe(
    tap((e) => {
      if (e instanceof HttpResponse && e.ok) cache.set(key, e);
    }),
  );
  if (!cached) return network;

  const cachedBody = JSON.stringify(cached.body);
  return concat(
    of(cached as HttpEvent<unknown>),
    network.pipe(
      // Ίδια δεδομένα: δεν ξαναζωγραφίζουμε τη σελίδα.
      filter((e) => !(e instanceof HttpResponse) || JSON.stringify(e.body) !== cachedBody),
      // Χωρίς δίκτυο: μένουν τα δεδομένα που ήδη φαίνονται, αντί για μήνυμα λάθους.
      catchError(() => EMPTY as Observable<HttpEvent<unknown>>),
    ),
  );
};
