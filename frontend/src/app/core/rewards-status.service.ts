import { httpResource } from '@angular/common/http';
import { Injectable, computed, effect, inject, linkedSignal, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';
import { URLS } from './api.service';
import { AuthService } from './auth.service';
import { PendingCount, RewardSummary } from './models';

/** Πόσο συχνά ξαναρωτάμε τον server (εκτός από κάθε αλλαγή σελίδας): οι πόντοι αλλάζουν όταν ο admin περάσει γκολ. */
const REFRESH_MS = 60_000;
const SEEN_KEY = 'team.rewardsSeen.';

/**
 * Οι «ειδοποιήσεις» των επιβραβεύσεων:
 *  - μέλος: οι πόντοι του (στο μενού, δίπλα στο προφίλ) και αν μόλις έφτασε τους πόντους για κάποιο δώρο
 *  - admin: πόσα αιτήματα εξαργύρωσης περιμένουν (το νούμερο στην καρτέλα «Επιβραβεύσεις»)
 * Ενημερώνεται σε κάθε αλλαγή σελίδας, κάθε λεπτό (αν η καρτέλα του browser φαίνεται) και μετά από κάθε ενέργεια.
 */
@Injectable({ providedIn: 'root' })
export class RewardsStatus {
  private readonly auth = inject(AuthService);

  // Ο admin δεν μαζεύει πόντους (δεν είναι μέλος)· ο επισκέπτης δεν ρωτάει τίποτα (θα έπαιρνε 401).
  private readonly summary = httpResource<RewardSummary>(() =>
    this.auth.isLoggedIn() && !this.auth.isAdmin() ? URLS.myRewardsSummary : undefined,
  );
  private readonly pending = httpResource<PendingCount>(() => (this.auth.isAdmin() ? URLS.adminRewardsPendingCount : undefined));

  /** Οι πόντοι μου· null = δεν ξέρουμε (επισκέπτης, admin, ή δεν φορτώθηκε ακόμα). */
  readonly points = computed(() => (this.summary.hasValue() ? this.summary.value().balance : null));
  /** Αιτήματα που περιμένουν τον admin. */
  readonly pendingCount = computed(() => (this.pending.hasValue() ? this.pending.value().count : 0));

  private readonly affordable = computed(() => (this.summary.hasValue() ? this.summary.value().affordableRewardIds : []));

  /** Τα δώρα για τα οποία ο χρήστης έχει ήδη ειδοποιηθεί (ανά χρήστη, στο localStorage). */
  private readonly seen = linkedSignal(() => readSeen(this.auth.user()?.id));

  /** Η σελίδα των επιβραβεύσεων είναι ανοιχτή: ό,τι υπάρχει εκεί το βλέπει ήδη, δεν χρειάζεται ειδοποίηση. */
  readonly viewingRewards = signal(false);

  /** Υπάρχει δώρο που μπορεί να πάρει και δεν το έχει δει ακόμα. */
  readonly hasNewGift = computed(() => {
    const seen = this.seen();
    return !this.viewingRewards() && this.affordable().some((id) => !seen.includes(id));
  });

  constructor() {
    const router = inject(Router);
    router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => this.refresh());
    setInterval(() => {
      if (document.visibilityState === 'visible') this.refresh();
    }, REFRESH_MS);

    effect(() => {
      const affordable = this.affordable();
      if (!this.summary.hasValue()) return;
      const seen = this.seen();
      // Βλέπει τη σελίδα των επιβραβεύσεων: όλα τα διαθέσιμα θεωρούνται «ειδωμένα».
      // Αλλιώς κρατάμε μόνο όσα είναι ακόμα διαθέσιμα: αν ξοδέψει τους πόντους και ξαναφτάσει, θα ειδοποιηθεί ξανά.
      const next = this.viewingRewards() ? affordable : seen.filter((id) => affordable.includes(id));
      if (!sameIds(next, seen)) this.saveSeen(next);
    });
  }

  /** «Άνοιγμα» ή ✕ στην ειδοποίηση: δεν την ξαναδείχνουμε για τα ίδια δώρα. */
  dismissGift(): void {
    this.saveSeen(this.affordable());
  }

  /** Ξαναρωτάει τον server (π.χ. μετά από εξαργύρωση ή διεκπεραίωση αιτήματος). */
  refresh(): void {
    if (this.auth.isAdmin()) this.pending.reload();
    else if (this.auth.isLoggedIn()) this.summary.reload();
  }

  private saveSeen(ids: string[]): void {
    this.seen.set(ids);
    const userId = this.auth.user()?.id;
    if (!userId) return;
    try {
      localStorage.setItem(SEEN_KEY + userId, JSON.stringify(ids));
    } catch {
      /* αγνοείται */
    }
  }
}

function readSeen(userId: string | undefined): string[] {
  if (!userId) return [];
  try {
    const ids = JSON.parse(localStorage.getItem(SEEN_KEY + userId) ?? '[]');
    return Array.isArray(ids) ? ids.filter((x): x is string => typeof x === 'string') : [];
  } catch {
    return [];
  }
}

function sameIds(a: string[], b: string[]): boolean {
  return a.length === b.length && a.every((id) => b.includes(id));
}
