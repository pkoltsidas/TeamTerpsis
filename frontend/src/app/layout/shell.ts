import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthDialogService } from '../core/auth-dialog.service';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME } from '../core/config';
import { AuthDialog } from '../shared/auth-dialog';
import { GiftNotice } from '../shared/gift-notice';
import { UserMenu } from '../shared/user-menu';
import { SiteFooter } from './site-footer';

/**
 * Το δημόσιο site: μενού επάνω σε υπολογιστή, κάτω στο κινητό, και το footer με τους χορηγούς.
 * Πάνω δεξιά: το προφίλ (συνδεδεμένος) ή το κουμπί «Σύνδεση» (επισκέπτης), που ανοίγει το παράθυρο σύνδεσης.
 */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UserMenu, SiteFooter, AuthDialog, GiftNotice],
  template: `
    <nav class="main-nav" aria-label="Κύριο μενού">
      <a class="brand" routerLink="/" [attr.aria-label]="teamName"><img [src]="teamLogo" alt="" width="40" height="40" /></a>
      <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" /></svg>
        Αρχική
      </a>
      <a routerLink="/news" routerLinkActive="active">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M3 11v2a1 1 0 0 0 1 1h2l5 4V6L6 10H4a1 1 0 0 0-1 1z" /><path d="M15 9a4 4 0 0 1 0 6M18 6a8 8 0 0 1 0 12" /></svg>
        Νέα
      </a>
      <a routerLink="/matches" routerLinkActive="active">
        <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M3 10h18M8 3v4M16 3v4" /></svg>
        Αγώνες
      </a>
      <a routerLink="/standings" routerLinkActive="active">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M8 4h8v5a4 4 0 0 1-8 0z" /><path d="M8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4M12 13v4M8 21h8M9 17h6" /></svg>
        Βαθμολογία
      </a>
      <a routerLink="/roster" routerLinkActive="active">
        <svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20a6.5 6.5 0 0 1 13 0" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 20a6 6 0 0 0-3-5.2" /></svg>
        Ρόστερ
      </a>
      <!-- Ακαδημία: μόνο στην πάνω μπάρα· στο κινητό ανοίγει από την Αρχική και τον Σύλλογο (το κάτω μενού μένει με 6) -->
      <a class="desk-only" routerLink="/academy" routerLinkActive="active" #academyLink="routerLinkActive">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M2 9l10-5 10 5-10 5z" /><path d="M6 11v5c3 2 9 2 12 0v-5M22 9v5" /></svg>
        Ακαδημία
      </a>
      <!-- Στο κινητό, όταν είσαι στην Ακαδημία, ενεργός είναι ο «Σύλλογος» -->
      <a routerLink="/about" routerLinkActive="active" [class.academy-here]="academyLink.isActive">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6z" /><path d="M7 10h10M8 14h8" /></svg>
        Σύλλογος
      </a>
      @if (auth.isLoggedIn()) {
        <app-user-menu class="nav-user" />
      } @else {
        <button type="button" class="btn btn-primary btn-small login-btn nav-user" (click)="dialog.open('login')">Σύνδεση</button>
      }
    </nav>
    <!-- Στο κινητό το μενού είναι κάτω, οπότε το προφίλ (ή η «Σύνδεση») μπαίνει πάνω δεξιά στη σελίδα. -->
    @if (auth.isLoggedIn()) {
      <app-user-menu class="float-user" />
    } @else {
      <button type="button" class="btn btn-primary btn-small login-btn float-user" (click)="dialog.open('login')">Σύνδεση</button>
    }
    <!-- «Ένα δώρο περιμένει»: όταν το μέλος έφτασε τους πόντους για κάποιο δώρο -->
    <app-gift-notice />
    <router-outlet />
    <!-- Χορηγοί και επικοινωνία: μόνο στο δημόσιο site (όχι στο admin) -->
    <app-site-footer />
    <!-- Το παράθυρο σύνδεσης / εγγραφής: μία φορά, για όλες τις σελίδες -->
    <app-auth-dialog />
  `,
  styles: `
    /* Τον χώρο για το κάτω μενού του κινητού τον κρατάει πλέον το footer, όχι κάθε σελίδα. */
    /*
     * Πλάτος του δημόσιου site: λίγο φαρδύτερο από το προεπιλεγμένο (1100px), ώστε μπάρα και σελίδες να μην είναι συμπιεσμένες.
     * Το --gutter ξαναδηλώνεται εδώ, αλλιώς θα κρατούσε το πλάτος του :root. Μπάρα, σελίδες και footer στοιχίζονται στις ίδιες άκρες.
     */
    :host {
      display: block;
      position: relative;
      --bottom-space: 32px;
      --content-w: 1240px;
      --gutter: max(16px, calc((100% - var(--content-w)) / 2));
    }
    .nav-user { justify-self: end; }
    .float-user { display: none; }
    /* Πάνω στο σκούρο μπλε της μπάρας / του header το κουμπί χρειάζεται ένα περίγραμμα για να ξεχωρίζει. */
    .login-btn { box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.4); white-space: nowrap; }

    /* ---------- Υπολογιστής: μπάρα επάνω ---------- */
    /*
     * Σήμα και ενότητες αριστερά, προφίλ / «Σύνδεση» δεξιά.
     * Η τελευταία στήλη (1fr) γεμίζει τον υπόλοιπο χώρο, ώστε το .nav-user να μένει τέρμα δεξιά.
     */
    .main-nav {
      position: sticky;
      top: 0;
      z-index: 10;
      display: grid;
      grid-template-columns: auto repeat(7, auto) 1fr;
      align-items: center;
      gap: 4px;
      height: 64px;
      padding: 0 var(--gutter);
      background: var(--brand-dark);
    }
    .brand {
      display: flex;
      align-items: center;
      justify-self: start;
      margin-right: 16px;
      text-decoration: none;
    }
    .brand img { width: 40px; height: 40px; object-fit: contain; background: #fff; border-radius: 8px; padding: 2px; }
    a:not(.brand) {
      display: flex;
      align-items: center;
      gap: 8px;
      min-height: 44px;
      padding: 0 14px;
      border-radius: 10px;
      text-decoration: none;
      color: var(--on-brand-muted);
      font-size: 15px;
      font-weight: 600;
      white-space: nowrap;
    }
    a:not(.brand):hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
    a.active:not(.brand) { color: var(--ink); background: var(--accent); font-weight: 800; }
    svg {
      width: 20px;
      height: 20px;
      fill: none;
      stroke: currentColor;
      stroke-width: 2;
      stroke-linecap: round;
      stroke-linejoin: round;
    }

    /* ---------- Tablet / μικρός υπολογιστής: η μπάρα να χωράει ---------- */
    @media (max-width: 1099px) {
      .main-nav { gap: 2px; }
      a:not(.brand) { gap: 6px; padding: 0 10px; }
    }
    @media (max-width: 899px) {
      a:not(.brand) svg { display: none; }
    }

    /* ---------- Κινητό (και οριζόντια): μενού κάτω ---------- */
    @media (max-width: 767px), (hover: none) and (pointer: coarse) and (max-height: 500px) {
      .main-nav {
        display: flex;
        position: fixed;
        top: auto;
        bottom: 0;
        left: 0;
        right: 0;
        height: calc(var(--nav-h) + env(safe-area-inset-bottom));
        padding: 0 0 env(safe-area-inset-bottom);
        background: #fff;
        border-top: 1px solid var(--line);
        justify-content: space-around;
        gap: 0;
        min-width: 0;
      }
      .brand, a.desk-only { display: none; }
      .nav-user { display: none; }
      .float-user {
        display: inline-block;
        position: absolute;
        top: calc(16px + env(safe-area-inset-top));
        right: 16px;
        z-index: 20;
      }
      button.float-user { display: inline-flex; }
      a:not(.brand) {
        flex: 1 1 0;
        min-width: 0;
        flex-direction: column;
        gap: 4px;
        min-height: 52px;
        padding: 0;
        justify-content: center;
        color: #5a6680;
        font-size: 11px;
      }
      a:not(.brand):hover { color: var(--brand); background: none; }
      a.active:not(.brand), a.academy-here { color: var(--brand); background: none; }
      a:not(.brand) svg { display: block; width: 24px; height: 24px; flex-shrink: 0; }
      a.active svg, a.academy-here svg { stroke-width: 2.4; }
    }
    @media (max-width: 359px) {
      a:not(.brand) { font-size: 10px; }
      a:not(.brand) svg { width: 22px; height: 22px; }
    }
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly dialog = inject(AuthDialogService);
  protected readonly teamName = TEAM_NAME;
  protected readonly teamLogo = TEAM_LOGO;
}
