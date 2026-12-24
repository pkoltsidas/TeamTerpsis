import { HttpErrorResponse } from '@angular/common/http';
import { Match, Outcome } from './models';

const dayFmt = new Intl.DateTimeFormat('el-GR', { weekday: 'short', day: 'numeric', month: 'short' });
const shortFmt = new Intl.DateTimeFormat('el-GR', { day: 'numeric', month: 'short' });
const timeFmt = new Intl.DateTimeFormat('el-GR', { hour: '2-digit', minute: '2-digit', hour12: false });

/** «Κυρ 14 Δεκ» */
export function matchDay(iso: string): string {
  return dayFmt.format(new Date(iso)).replace(',', '');
}

/** «14 Δεκ» */
export function shortDate(iso: string): string {
  return shortFmt.format(new Date(iso));
}

/** «15:00» */
export function time(iso: string): string {
  return timeFmt.format(new Date(iso));
}

/** «σήμερα», «αύριο», «σε 3 μέρες» */
export function daysUntil(iso: string): string {
  const start = new Date();
  start.setHours(0, 0, 0, 0);
  const target = new Date(iso);
  target.setHours(0, 0, 0, 0);
  const days = Math.round((target.getTime() - start.getTime()) / 86_400_000);
  if (days <= 0) return 'σήμερα';
  if (days === 1) return 'αύριο';
  return `σε ${days} μέρες`;
}

/** Για ανακοινώσεις: «Σήμερα · 10:15», «Χθες · 21:40», «8 Δεκ» */
export function posted(iso: string): string {
  const d = new Date(iso);
  const today = new Date();
  const yesterday = new Date();
  yesterday.setDate(today.getDate() - 1);
  if (d.toDateString() === today.toDateString()) return `Σήμερα · ${time(iso)}`;
  if (d.toDateString() === yesterday.toDateString()) return `Χθες · ${time(iso)}`;
  return shortDate(iso);
}

export const OUTCOME_LABEL: Record<Outcome, string> = { WIN: 'Νίκη', DRAW: 'Ισοπαλία', LOSS: 'Ήττα' };

/** «2 – 1» */
export function score(m: Match): string {
  return `${m.homeScore ?? '-'} – ${m.awayScore ?? '-'}`;
}

/** Ο αντίπαλος της δικής μας ομάδας σε έναν αγώνα. */
export function opponent(m: Match): string {
  return m.homeTeam.ourTeam ? m.awayTeam.name : m.homeTeam.name;
}

/** Αρχικά για το σήμα όταν δεν υπάρχει λογότυπο: «Ομάδα Β» → «ΟΒ». */
export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0])
    .join('')
    .toUpperCase();
}

/** Το μήνυμα σφάλματος του backend (ProblemDetail), στα ελληνικά. */
export function errorMessage(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return 'Δεν υπάρχει σύνδεση με τον server. Δοκίμασε ξανά.';
    const body = e.error as { detail?: string; errors?: Record<string, string> } | null;
    if (body?.errors) {
      const first = Object.entries(body.errors)[0];
      if (first) return `${body.detail ?? 'Μη έγκυρα στοιχεία'}: ${first[0]} ${first[1]}`;
    }
    if (body?.detail) return body.detail;
    if (e.status === 403) return 'Δεν έχεις δικαίωμα γι’ αυτή την ενέργεια.';
  }
  return 'Κάτι πήγε στραβά. Δοκίμασε ξανά.';
}

const euroFmt = new Intl.NumberFormat('el-GR', { style: 'currency', currency: 'EUR' });
const longDateFmt = new Intl.DateTimeFormat('el-GR', { day: 'numeric', month: 'long', year: 'numeric' });

/** 1500 → «15,00 €» */
export function euros(cents: number): string {
  return euroFmt.format(cents / 100);
}

/** «2027-01-16» → «16 Ιανουαρίου 2027» (χωρίς μετατροπή ζώνης ώρας: είναι σκέτη ημερομηνία). */
export function longDate(isoDate: string): string {
  const [y, m, d] = isoDate.split('-').map(Number);
  return longDateFmt.format(new Date(y, m - 1, d));
}

/** Για αναζήτηση ονομάτων: πεζά και χωρίς τόνους («Κώστας» = «κωστας»). */
export function normalizeName(s: string): string {
  return s.normalize('NFD').replace(/\p{M}/gu, '').toLocaleLowerCase('el').replace(/ς/g, 'σ').trim();
}
