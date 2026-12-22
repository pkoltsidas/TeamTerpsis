import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { RewardsStatus } from '../core/rewards-status.service';

/**
 * Η ειδοποίηση πάνω δεξιά όταν το μέλος έφτασε τους πόντους για κάποιο δώρο.
 * «Άνοιγμα» → σελίδα επιβραβεύσεων· ✕ → κλείνει. Και στις δύο περιπτώσεις δεν ξαναεμφανίζεται για τα ίδια δώρα.
 */
@Component({
  selector: 'app-gift-notice',
  template: `
    <!-- Η περιοχή υπάρχει πάντα, ώστε οι αναγνώστες οθόνης να ανακοινώσουν την ειδοποίηση όταν εμφανιστεί -->
    <div role="status" aria-live="polite">
      @if (status.hasNewGift()) {
        <div class="notice">
          <span class="trophy" aria-hidden="true">🏆</span>
          <p class="text"><strong>Έχεις 1 νέα ειδοποίηση:</strong> Ένα δώρο περιμένει να το ανακαλύψεις</p>
          <button type="button" class="close" aria-label="Κλείσιμο" (click)="status.dismissGift()">
            <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18" /></svg>
          </button>
          <button type="button" class="btn btn-primary btn-small open" (click)="open()">Άνοιγμα</button>
        </div>
      }
    </div>
  `,
  styles: `
    .notice {
      position: fixed;
      top: 76px;
      right: var(--gutter);
      z-index: 30;
      width: min(380px, calc(100% - 32px));
      display: grid;
      grid-template-columns: auto 1fr auto;
      align-items: start;
      gap: 4px 12px;
      padding: 14px 10px 14px 16px;
      background: var(--card);
      color: var(--ink);
      border: 1px solid var(--line);
      border-left: 4px solid #f2c200;
      border-radius: 16px;
      box-shadow: 0 16px 40px rgba(6, 26, 61, 0.22);
      animation: slide-in 0.25s ease-out;
    }
    .trophy { font-size: 32px; line-height: 1; grid-row: span 2; margin-top: 2px; }
    .text { margin: 2px 0 0; font-size: 15px; line-height: 1.4; }
    .text strong { display: block; font-weight: 800; }
    .close {
      width: 36px;
      height: 36px;
      margin: -6px 0 0;
      border: 0;
      border-radius: 10px;
      background: none;
      color: var(--muted);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
    }
    .close:hover { background: var(--bg); color: var(--ink); }
    .close svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 2.2; stroke-linecap: round; }
    .open { grid-column: 2; justify-self: start; margin-top: 6px; }
    @keyframes slide-in { from { opacity: 0; transform: translateY(-8px); } }
    @media (prefers-reduced-motion: reduce) { .notice { animation: none; } }

    /* Κινητό (ίδιο query με το κάτω μενού): κάτω από το προφίλ πάνω δεξιά */
    @media (max-width: 767px), (hover: none) and (pointer: coarse) and (max-height: 500px) {
      .notice { top: calc(68px + env(safe-area-inset-top)); right: 16px; }
    }
  `,
})
export class GiftNotice {
  protected readonly status = inject(RewardsStatus);
  private readonly router = inject(Router);

  protected open(): void {
    this.status.dismissGift();
    this.router.navigate(['/account'], { queryParams: { tab: 'rewards' } });
  }
}
