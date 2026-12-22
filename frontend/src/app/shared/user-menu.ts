import { Component, ElementRef, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { RewardsStatus } from '../core/rewards-status.service';
import { Avatar } from './avatar';

/**
 * Το εικονίδιο προφίλ (πάνω δεξιά): η φωτογραφία ή τα αρχικά του λογαριασμού, και δίπλα οι πόντοι του μέλους
 * (σύνδεσμος στις επιβραβεύσεις· ο admin δεν μαζεύει πόντους, οπότε δεν τους βλέπει).
 * Με κλικ ανοίγει μενού: Ρυθμίσεις λογαριασμού, Διαχείριση (μόνο για admin) και Αποσύνδεση.
 */
@Component({
  selector: 'app-user-menu',
  imports: [RouterLink, Avatar],
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(document:keydown.escape)': 'close()',
  },
  template: `
    @let points = rewards.points();
    @if (points !== null) {
      <a class="points" routerLink="/account" [queryParams]="{ tab: 'rewards' }" [attr.aria-label]="points + ' πόντοι: οι επιβραβεύσεις μου'">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1L3.2 9.5l6.1-.9z" /></svg>
        {{ points }}<span class="unit">&nbsp;πόντοι</span>
      </a>
    }
    <button
      type="button"
      class="avatar"
      [attr.aria-label]="'Λογαριασμός: ' + (auth.user()?.fullName ?? '')"
      aria-haspopup="menu"
      [attr.aria-expanded]="open()"
      (click)="toggle()"
    >
      <app-avatar [name]="auth.user()?.fullName ?? ''" [url]="auth.user()?.avatarUrl ?? null" [size]="36" />
    </button>

    @if (open()) {
      <div class="menu" role="menu">
        <div class="who">
          <app-avatar class="big" [name]="auth.user()?.fullName ?? ''" [url]="auth.user()?.avatarUrl ?? null" [size]="44" />
          <div class="who-text">
            <strong>{{ auth.user()?.fullName }}</strong>
            <span class="muted small">{{ auth.user()?.email }}</span>
            @if (auth.isAdmin()) { <span class="badge badge-accent">ADMIN</span> }
          </div>
        </div>

        <a role="menuitem" class="item" routerLink="/account" (click)="close()">
          <svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="8" r="4" /><path d="M4 21a8 8 0 0 1 16 0" /></svg>
          Ρυθμίσεις λογαριασμού
        </a>
        @if (auth.isAdmin()) {
          <a role="menuitem" class="item" routerLink="/admin" (click)="close()">
            <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></svg>
            Διαχείριση ομάδας
          </a>
        }
        <button role="menuitem" type="button" class="item danger" (click)="logout()">
          <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9" /></svg>
          Αποσύνδεση
        </button>
      </div>
    }
  `,
  styles: `
    :host { position: relative; display: inline-flex; align-items: center; gap: 8px; }
    .points {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      min-height: 32px;
      padding: 0 12px 0 9px;
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.14);
      color: #fff;
      font-size: 14px;
      font-weight: 800;
      text-decoration: none;
      white-space: nowrap;
    }
    .points:hover { background: rgba(255, 255, 255, 0.24); }
    .points:focus-visible { outline: 2px solid #fff; outline-offset: 2px; }
    .points svg { width: 16px; height: 16px; fill: #f2c200; stroke: none; }
    /* Στο κινητό μόνο το νούμερο, για να χωράει δίπλα στο προφίλ */
    @media (max-width: 767px) { .unit { display: none; } }
    .avatar {
      width: 40px;
      height: 40px;
      border-radius: 50%;
      border: 2px solid #fff;
      background: var(--accent);
      color: var(--brand-dark);
      padding: 0;
      overflow: hidden;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
      flex-shrink: 0;
    }
    button.avatar:hover { box-shadow: 0 0 0 3px rgba(255, 255, 255, 0.3); }
    button.avatar:focus-visible { outline: 2px solid #fff; outline-offset: 2px; }
    .big { flex-shrink: 0; }

    .menu {
      position: absolute;
      top: calc(100% + 8px);
      right: 0;
      z-index: 50;
      width: 260px;
      background: var(--card);
      color: var(--ink);
      border-radius: 14px;
      box-shadow: 0 12px 32px rgba(6, 26, 61, 0.24);
      padding: 8px;
      display: flex;
      flex-direction: column;
    }
    .who { display: flex; align-items: center; gap: 12px; padding: 8px 8px 12px; border-bottom: 1px solid var(--line); margin-bottom: 6px; }
    .who-text { display: flex; flex-direction: column; gap: 2px; min-width: 0; align-items: flex-start; }
    .who-text strong { font-size: 15px; }
    .who-text .small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 180px; }
    .item {
      display: flex;
      align-items: center;
      gap: 10px;
      min-height: 44px;
      padding: 0 10px;
      border: 0;
      border-radius: 10px;
      background: none;
      color: var(--ink);
      font-size: 15px;
      font-weight: 600;
      text-decoration: none;
      text-align: left;
      cursor: pointer;
    }
    .item:hover, .item:focus-visible { background: var(--accent-soft); }
    .item.danger { color: var(--loss-fg); }
    .item.danger:hover { background: var(--loss-bg); }
    .item svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
  `,
})
export class UserMenu {
  protected readonly auth = inject(AuthService);
  protected readonly rewards = inject(RewardsStatus);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly open = signal(false);

  protected toggle(): void {
    this.open.update((v) => !v);
  }

  protected close(): void {
    this.open.set(false);
  }

  protected logout(): void {
    this.close();
    this.auth.logout();
  }

  /** Κλείνει το μενού όταν πατηθεί οπουδήποτε έξω από αυτό. */
  protected onDocumentClick(event: MouseEvent): void {
    if (this.open() && !this.host.nativeElement.contains(event.target as Node)) {
      this.close();
    }
  }
}
