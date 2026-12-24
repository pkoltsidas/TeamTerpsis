import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { URLS } from '../core/api.service';
import { posted } from '../core/format';
import { Announcement } from '../core/models';

@Component({
  selector: 'app-news',
  template: `
    <header class="page-header"><h1>Ανακοινώσεις</h1></header>
    <main class="page-body">
      <!-- Ομάδα ή ακαδημία· η επιλογή μένει στο URL (?section=academy) -->
      <div class="chips" role="group" aria-label="Ενότητα">
        <button type="button" class="chip" [class.on]="!isAcademy()" [attr.aria-pressed]="!isAcademy()" (click)="go(null)">Ομάδα</button>
        <button type="button" class="chip" [class.on]="isAcademy()" [attr.aria-pressed]="isAcademy()" (click)="go('academy')">Ακαδημία</button>
      </div>
      @if (list.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκαν οι ανακοινώσεις.</p>
      } @else if (!list.hasValue()) {
        <div class="skeleton"></div><div class="skeleton"></div>
      } @else {
        @for (a of list.value(); track a.id) {
          <article class="card item" [class.pinned]="a.pinned">
            @if (a.imageUrl) {
              <img class="photo" [src]="a.imageUrl" alt="" />
            }
            <div class="meta">
              @if (a.pinned) { <span class="badge badge-accent">ΚΑΡΦΙΤΣΩΜΕΝΗ</span> }
              <span class="muted small">{{ posted(a.createdAt) }}</span>
            </div>
            <h2>{{ a.title }}</h2>
            <p class="body" [class.clamped]="!open().has(a.id)">{{ a.body }}</p>
            @if (a.body.length > 160) {
              <button class="more" type="button" (click)="toggle(a.id)" [attr.aria-expanded]="open().has(a.id)">
                {{ open().has(a.id) ? 'Λιγότερα' : 'Περισσότερα' }}
              </button>
            }
          </article>
        } @empty {
          <p class="empty">Δεν υπάρχουν ανακοινώσεις ακόμα.</p>
        }
      }
    </main>
  `,
  styles: `
    .chips { display: flex; gap: 8px; }
    .chip { min-height: 40px; padding: 0 16px; border-radius: 999px; border: 1px solid var(--input-line); background: var(--card); color: var(--ink-2); font-size: 14px; font-weight: 700; cursor: pointer; }
    .chip.on { background: var(--brand); border-color: var(--brand); color: #fff; }
    .item { display: flex; flex-direction: column; gap: 6px; overflow: hidden; }
    .pinned { border: 2px solid var(--accent); }
    .photo { width: calc(100% + 32px); margin: -14px -16px 8px; aspect-ratio: 16 / 7; object-fit: cover; display: block; }
    .meta { display: flex; gap: 8px; align-items: center; }
    h2 { font-size: 17px; font-weight: 800; }
    .body { font-size: 15px; line-height: 1.5; color: var(--ink-2); white-space: pre-line; }
    .clamped { display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
    .more { align-self: flex-start; background: none; border: 0; padding: 6px 0; color: var(--brand); font-weight: 700; cursor: pointer; min-height: 44px; }
  `,
})
export class News {
  private readonly router = inject(Router);

  /** Από το URL: ?section=academy για τα νέα της ακαδημίας· αλλιώς της ομάδας. */
  readonly section = input<string>();
  protected readonly isAcademy = computed(() => this.section() === 'academy');

  protected readonly list = httpResource<Announcement[]>(() => (this.isAcademy() ? URLS.academyNews : URLS.announcements));
  protected readonly open = signal(new Set<string>());
  protected readonly posted = posted;

  protected go(section: 'academy' | null): void {
    this.router.navigate([], { queryParams: { section }, replaceUrl: true });
  }

  protected toggle(id: string): void {
    this.open.update((s) => {
      const next = new Set(s);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }
}
