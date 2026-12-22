import { httpResource } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { AuthService } from '../core/auth.service';
import { API_BASE } from '../core/config';

/**
 * Η φωτογραφία προφίλ ενός χρήστη, ή τα αρχικά του σε κύκλο.
 * Η εικόνα θέλει token, οπότε δεν μπαίνει απευθείας σε <img src>: τη φέρνουμε με
 * το HttpClient (που βάζει το token) και τη δείχνουμε ως blob URL.
 */
@Component({
  selector: 'app-avatar',
  template: `
    <span class="avatar" [style.width.px]="size()" [style.height.px]="size()" [style.font-size.px]="size() * 0.38" aria-hidden="true">
      @if (objectUrl(); as src) {
        <img [src]="src" alt="" />
      } @else {
        {{ initials() }}
      }
    </span>
  `,
  styles: `
    :host { display: inline-flex; }
    .avatar {
      border-radius: 50%;
      background: var(--accent);
      color: var(--brand-dark);
      font-weight: 800;
      letter-spacing: 0.02em;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
      flex-shrink: 0;
    }
    img { width: 100%; height: 100%; object-fit: cover; display: block; }
  `,
})
export class Avatar {
  readonly name = input.required<string>();
  /** Το avatarUrl του χρήστη (null = χωρίς φωτογραφία). */
  readonly url = input<string | null>(null);
  readonly size = input(40);

  private readonly auth = inject(AuthService);

  // Επισκέπτης: καμία κλήση (θα έδινε 401), μόνο τα αρχικά.
  private readonly image = httpResource.blob(() => {
    const url = this.url();
    return url && this.auth.isLoggedIn() ? url.replace(/^\/api/, API_BASE) : undefined;
  });

  protected readonly objectUrl = signal<string | null>(null);

  /** «Παντελής Κολτσίδας» → «ΠΚ», «Νίκος» → «Ν». */
  protected readonly initials = computed(() => {
    const parts = this.name().trim().split(/\s+/).filter(Boolean);
    if (parts.length === 0) return '?';
    const last = parts.length > 1 ? parts[parts.length - 1][0] : '';
    return (parts[0][0] + last).toLocaleUpperCase('el');
  });

  constructor() {
    effect((onCleanup) => {
      const blob = this.url() && this.auth.isLoggedIn() ? this.image.value() : undefined;
      if (!blob) {
        this.objectUrl.set(null);
        return;
      }
      const src = URL.createObjectURL(blob);
      this.objectUrl.set(src);
      onCleanup(() => URL.revokeObjectURL(src));
    });
  }
}
