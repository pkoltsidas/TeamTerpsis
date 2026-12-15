import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { API_BASE } from './config';
import { AuthResponse, User } from './models';

const TOKEN_KEY = 'team.token';
const USER_KEY = 'team.user';

/** Κρατάει τον συνδεδεμένο χρήστη και το token (στο localStorage, ώστε να μένει συνδεδεμένος). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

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

  // ---------- Ξέχασα τον κωδικό ----------

  /** Ο server απαντά πάντα το ίδιο, είτε υπάρχει λογαριασμός με αυτό το email είτε όχι. */
  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>(`${API_BASE}/auth/password/forgot`, { email });
  }

  /** Ελέγχει αν ο σύνδεσμος από το email ισχύει ακόμα (400 αν όχι). */
  verifyResetToken(token: string): Observable<void> {
    return this.http.post<void>(`${API_BASE}/auth/password/reset/verify`, { token });
  }

  /** Μετά την αλλαγή ο server ακυρώνει όλες τις συνδέσεις, οπότε σβήνουμε και την τοπική. */
  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http
      .post<void>(`${API_BASE}/auth/password/reset`, { token, newPassword })
      .pipe(tap(() => this.clearSession()));
  }

  // ---------- Ο λογαριασμός μου ----------

  /** Όνομα και email. Ο server δίνει νέο token (το παλιό δεν ισχύει αν άλλαξε το email). */
  updateProfile(fullName: string, email: string, currentPassword: string | null): Observable<AuthResponse> {
    return this.http
      .put<AuthResponse>(`${API_BASE}/me`, { fullName, email, currentPassword })
      .pipe(tap((r) => this.store(r)));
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

  logout(): void {
    this.clearSession();
    this.router.navigateByUrl('/login');
  }

  private clearSession(): void {
    this.token.set(null);
    this.user.set(null);
    storageRemove(TOKEN_KEY);
    storageRemove(USER_KEY);
  }

  private store(r: AuthResponse): void {
    this.token.set(r.token);
    this.user.set(r.user);
    storageSet(TOKEN_KEY, r.token);
    storageSet(USER_KEY, JSON.stringify(r.user));
  }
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
