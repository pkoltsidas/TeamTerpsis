import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TEAM_LOGO, TEAM_NAME } from '../core/config';
import { UserMenu } from '../shared/user-menu';

/** Οι οθόνες του χρήστη: μενού επάνω σε υπολογιστή, κάτω στο κινητό. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, UserMenu],
  template: `
    <nav class="main-nav" aria-label="Κύριο μενού">
      <a class="brand" routerLink="/" [attr.aria-label]="teamName"><img [src]="teamLogo" alt="" width="36" height="36" /><span class="brand-name">{{ teamName }}</span></a>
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
      <a routerLink="/about" routerLinkActive="active">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6z" /><path d="M7 10h10M8 14h8" /></svg>
        Σύλλογος
      </a>
      <app-user-menu class="nav-user" />
    </nav>
    <!-- Στο κινητό το μενού είναι κάτω, οπότε το προφίλ μπαίνει πάνω δεξιά στη σελίδα. -->
    <app-user-menu class="float-user" />
    <router-outlet />
  `,
  styles: `
    :host { display: block; position: relative; }
    .nav-user { margin-left: 12px; }
    .float-user { display: none; }

    /* ---------- Υπολογιστής: μπάρα επάνω ---------- */
    .main-nav {
      position: sticky;
      top: 0;
      z-index: 10;
      display: flex;
      align-items: center;
      gap: 4px;
      height: 64px;
      padding: 0 var(--gutter);
      background: var(--brand-dark);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-right: auto;
      color: #fff;
      font-size: 18px;
      font-weight: 800;
      text-decoration: none;
    }
    .brand img { width: 36px; height: 36px; object-fit: contain; background: #fff; border-radius: 8px; padding: 2px; }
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
      .brand-name { display: none; }
      a:not(.brand) { gap: 6px; padding: 0 10px; }
      .nav-user { margin-left: 8px; }
    }
    @media (max-width: 899px) {
      a:not(.brand) svg { display: none; }
    }

    /* ---------- Κινητό (και οριζόντια): μενού κάτω ---------- */
    @media (max-width: 767px), (hover: none) and (pointer: coarse) and (max-height: 500px) {
      .main-nav {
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
      .brand { display: none; }
      .nav-user { display: none; }
      .float-user {
        display: inline-block;
        position: absolute;
        top: calc(16px + env(safe-area-inset-top));
        right: 16px;
        z-index: 20;
      }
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
      a.active:not(.brand) { color: var(--brand); background: none; }
      a:not(.brand) svg { display: block; width: 24px; height: 24px; flex-shrink: 0; }
      a.active svg { stroke-width: 2.4; }
    }
    @media (max-width: 359px) {
      a:not(.brand) { font-size: 10px; }
      a:not(.brand) svg { width: 22px; height: 22px; }
    }
  `,
})
export class Shell {
  protected readonly teamName = TEAM_NAME;
  protected readonly teamLogo = TEAM_LOGO;
}
