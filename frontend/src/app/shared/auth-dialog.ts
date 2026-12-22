import { Component, ElementRef, afterRenderEffect, inject, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { AuthDialogService, AuthMode } from '../core/auth-dialog.service';
import { TEAM_LOGO, TEAM_NAME } from '../core/config';
import { LoginForm } from './login-form';
import { RegisterForm } from './register-form';

/**
 * Το παράθυρο σύνδεσης / εγγραφής, πάνω από τη σελίδα (native <dialog>, χωρίς inline script: περνάει το CSP).
 * Μπαίνει μία φορά, στο shell· ανοίγει και κλείνει από το AuthDialogService.
 * Κλείνει με ✕, Esc ή κλικ έξω από αυτό. Στο κινητό ανοίγει από κάτω (bottom sheet).
 */
@Component({
  selector: 'app-auth-dialog',
  imports: [LoginForm, RegisterForm],
  template: `
    <dialog
      #dlg
      aria-labelledby="auth-dialog-title"
      (close)="onClosed()"
      (mousedown)="onMouseDown($event, dlg)"
      (click)="onClick($event, dlg)"
    >
      <div class="body">
        <button type="button" class="close" aria-label="Κλείσιμο" (click)="dialog.close()">
          <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18" /></svg>
        </button>
        <div class="brand">
          <img [src]="teamLogo" alt="" width="44" height="44" />
          <span>{{ teamName }}</span>
        </div>
        @if (dialog.notice()) {
          <p class="notice" role="status">{{ dialog.notice() }}</p>
        }
        @switch (dialog.mode()) {
          @case ('login') {
            <app-login-form (done)="done()" (switchMode)="dialog.switchTo('register')" />
          }
          @case ('register') {
            <app-register-form (done)="done()" (switchMode)="dialog.switchTo('login')" />
          }
        }
      </div>
    </dialog>
  `,
  styles: `
    dialog {
      border: 0;
      padding: 0;
      width: calc(100% - 32px);
      max-width: 440px;
      max-height: calc(100dvh - 32px);
      overflow: auto;
      overscroll-behavior: contain;
      border-radius: 24px;
      background: var(--bg);
      color: var(--ink);
      box-shadow: 0 24px 64px rgba(6, 26, 61, 0.35);
    }
    dialog[open] { animation: pop 0.18s ease-out; }
    dialog::backdrop { background: rgba(6, 26, 61, 0.55); }
    .body { position: relative; padding: 28px; }
    .close {
      position: absolute;
      top: 12px;
      right: 12px;
      width: 44px;
      height: 44px;
      border: 0;
      border-radius: 12px;
      background: none;
      color: var(--muted);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
    }
    .close:hover { background: var(--line); color: var(--ink); }
    .close svg { width: 22px; height: 22px; fill: none; stroke: currentColor; stroke-width: 2.2; stroke-linecap: round; }
    .brand { display: flex; align-items: center; gap: 12px; margin: 0 48px 20px 0; font-weight: 800; color: var(--brand); }
    .brand img { width: 44px; height: 44px; object-fit: contain; background: #fff; border-radius: 10px; padding: 2px; flex-shrink: 0; }
    .notice {
      margin: 0 0 16px;
      padding: 12px 14px;
      border-radius: 12px;
      background: var(--accent-soft);
      color: var(--ink-2);
      font-size: 14px;
      font-weight: 600;
    }
    @keyframes pop { from { opacity: 0; transform: translateY(8px) scale(0.98); } }

    /* Κινητό (ίδιο query με το κάτω μενού): όλο το πλάτος, από κάτω, με κύλιση μέσα του */
    @media (max-width: 767px), (hover: none) and (pointer: coarse) and (max-height: 500px) {
      dialog {
        width: 100%;
        max-width: 100%;
        max-height: calc(100dvh - 16px - env(safe-area-inset-top));
        margin: auto 0 0;
        border-radius: 24px 24px 0 0;
      }
      dialog[open] { animation-name: sheet; }
      .body { padding: 24px 20px calc(24px + env(safe-area-inset-bottom)); }
    }
    @keyframes sheet { from { transform: translateY(100%); } }
    @media (prefers-reduced-motion: reduce) {
      dialog[open] { animation: none; }
    }
  `,
})
export class AuthDialog {
  protected readonly dialog = inject(AuthDialogService);
  private readonly router = inject(Router);
  private readonly dlg = viewChild.required<ElementRef<HTMLDialogElement>>('dlg');

  protected readonly teamName = TEAM_NAME;
  protected readonly teamLogo = TEAM_LOGO;

  /** Το κουμπί (ή ο σύνδεσμος) που το άνοιξε: εκεί γυρίζει η εστίαση όταν κλείσει. */
  private opener: HTMLElement | null = null;
  /**
   * Η φόρμα στην οποία έχουμε ήδη βάλει την εστίαση. Εστιάζουμε ΜΟΝΟ όταν ανοίγει το παράθυρο ή αλλάζει φόρμα:
   * αν το κάναμε σε κάθε render (π.χ. σε κάθε πλήκτρο ή στη μέτρηση του κλειδώματος), ο χρήστης θα γύριζε
   * συνέχεια στο email και δεν θα μπορούσε να γράψει τον κωδικό.
   */
  private focusedMode: AuthMode | null = null;
  /** Το κλικ ξεκίνησε έξω από το παράθυρο (όχι επιλογή κειμένου που τελείωσε έξω). */
  protected downOnBackdrop = false;

  constructor() {
    // Μετά το render: υπάρχει ήδη η σωστή φόρμα, άρα μπορούμε να εστιάσουμε στο πρώτο της πεδίο.
    afterRenderEffect(() => {
      const mode = this.dialog.mode();
      const el = this.dlg().nativeElement;
      if (mode) {
        if (!el.open) {
          this.opener = document.activeElement instanceof HTMLElement ? document.activeElement : null;
          el.showModal();
        }
        if (mode !== this.focusedMode) {
          this.focusedMode = mode;
          el.querySelector<HTMLInputElement>('input')?.focus();
        }
      } else {
        this.focusedMode = null;
        if (el.open) el.close();
      }
    });
  }

  /**
   * Μέθοδος και όχι έκφραση στο template: το «downOnBackdrop = …» επιστρέφει false σε κλικ πάνω σε πεδίο,
   * και το Angular τότε καλεί preventDefault(), οπότε το πεδίο δεν έπαιρνε ποτέ την εστίαση.
   */
  protected onMouseDown(event: MouseEvent, el: HTMLDialogElement): void {
    this.downOnBackdrop = event.target === el;
  }

  /** Κλικ στο backdrop: ο στόχος είναι το ίδιο το <dialog> (το .body καλύπτει όλο το περιεχόμενο). */
  protected onClick(event: MouseEvent, el: HTMLDialogElement): void {
    if (event.target === el && this.downOnBackdrop) this.dialog.close();
    this.downOnBackdrop = false;
  }

  /** Κλείσιμο από τον browser (Esc) ή από εμάς: ενημερώνουμε το service και επιστρέφουμε την εστίαση. */
  protected onClosed(): void {
    if (this.dialog.mode() !== null) this.dialog.close();
    this.focusedMode = null;
    const opener = this.opener;
    this.opener = null;
    if (opener?.isConnected) opener.focus();
  }

  /** Επιτυχής σύνδεση / εγγραφή: κλείνει, και αν ζητήθηκε σελίδα μόνο για μέλη πάει εκεί. */
  protected done(): void {
    const url = this.dialog.returnUrl();
    this.dialog.close();
    if (url) this.router.navigateByUrl(url);
  }
}
