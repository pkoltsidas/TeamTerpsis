import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { ResponseCache } from './cache.interceptor';
import { API_BASE } from './config';
import { AuthResponse, User } from './models';

const TOKEN_KEY = 'team.token';
const USER_KEY = 'team.user';

/** Κρατάει τον συνδεδεμένο χρήστη και το token (στο localStorage, ώστε να μένει συνδεδεμένος). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly cache = inject(ResponseCache);

  readonly token = signal<string | null>(storageGet(TOKEN_KEY));
  readonly user = signal<User | null>(parseUser(storageGet(USER_KEY)));

  readonly isLoggedIn = computed(() => this.token() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  readonly firstName = computed(() => this.user()?.fullName.split(' ')[0] ?? '');

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API_BASE}/auth/login`, { email, password })
      .pipe(tap((r) => this.store(r)));
  }

  register(fullName: string, email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API_BASE}/auth/register`, { fullName, email, password })
      .pipe(tap((r) => this.store(r)));
  }

  // ---------- Ο λογαριασμός μου ----------

  /** Όνομα και email. Ο server δίνει νέο token (το παλιό δεν ισχύει αν άλλαξε το email). */
  updateProfile(fullName: string, email: string, currentPassword: string | null): Observable<AuthResponse> {
    return this.http
      .put<AuthResponse>(`${API_BASE}/me`, { fullName, email, currentPassword })
      .pipe(tap((r) => this.store(r)));
  }

  /** Ο 10ψήφιος κωδικός μέλους (για πληρωμή με μετρητά και παραλαβή δώρων). */
  memberCode(): Observable<{ memberCode: string }> {
    return this.http.get<{ memberCode: string }>(`${API_BASE}/me/member-code`);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.put<void>(`${API_BASE}/me/password`, { currentPassword, newPassword });
  }

  uploadAvatar(image: Blob): Observable<User> {
    const body = new FormData();
    body.append('file', image, 'avatar.jpg');
    return this.http.put<User>(`${API_BASE}/me/avatar`, body).pipe(tap((u) => this.setUser(u)));
  }

  removeAvatar(): Observable<User> {
    return this.http.delete<User>(`${API_BASE}/me/avatar`).pipe(tap((u) => this.setUser(u)));
  }

  /** Μετά τη διαγραφή ο χρήστης αποσυνδέεται. */
  deleteAccount(password: string): Observable<void> {
    return this.http.post<void>(`${API_BASE}/me/delete`, { password }).pipe(tap(() => this.logout()));
  }

  /** Ξαναφορτώνει τον χρήστη από τον server (π.χ. αν άλλαξε ο ρόλος του). */
  refreshMe(): void {
    if (!this.isLoggedIn()) return;
    this.http.get<User>(`${API_BASE}/me`).subscribe({ next: (u) => this.setUser(u) });
  }

  private setUser(u: User): void {
    this.user.set(u);
    storageSet(USER_KEY, JSON.stringify(u));
  }

  /**
   * Ο χρήστης μένει στη σελίδα που ήταν (το site είναι δημόσιο),
   * εκτός αν είναι σελίδα μόνο για μέλη: τότε στην αρχική.
   */
  logout(): void {
    this.token.set(null);
    this.user.set(null);
    storageRemove(TOKEN_KEY);
    storageRemove(USER_KEY);
    // Καμία απάντηση του προηγούμενου χρήστη στην προσωρινή μνήμη
    this.cache.clear();
    if (isMembersOnly(this.router.url)) this.router.navigateByUrl('/');
  }

  private store(r: AuthResponse): void {
    // Νέα σύνδεση: οι απαντήσεις που κρατήσαμε ως επισκέπτης (ή ως άλλος χρήστης) δεν ισχύουν
    if (r.token !== this.token()) this.cache.clear();
    this.token.set(r.token);
    this.user.set(r.user);
    storageSet(TOKEN_KEY, r.token);
    storageSet(USER_KEY, JSON.stringify(r.user));
  }
}

/** Οι σελίδες που θέλουν σύνδεση (authGuard): /account, /payment/…, /admin/… */
function isMembersOnly(url: string): boolean {
  const path = url.split(/[?#]/)[0];
  return /^\/(account|admin)(\/|$)/.test(path) || path.startsWith('/payment/');
}

// Το localStorage μπορεί να μην είναι διαθέσιμο (π.χ. ιδιωτική περιήγηση): δεν σπάμε το app.
function storageGet(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}
function storageSet(key: string, value: string): void {
  try {
    localStorage.setItem(key, value);
  } catch {
    /* αγνοείται */
  }
}
function storageRemove(key: string): void {
  try {
    localStorage.removeItem(key);
  } catch {
    /* αγνοείται */
  }
}
function parseUser(raw: string | null): User | null {
  if (!raw) return null;
  try {
    return JSON.parse(raw) as User;
  } catch {
    return null;
  }
}
