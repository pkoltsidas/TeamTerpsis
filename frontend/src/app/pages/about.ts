import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { About as AboutData, TeamContact } from '../core/models';

/** «Σύλλογος»: περιγραφή, ιστορία και αξίες. Τα κείμενα έρχονται από τον server και τα αλλάζει ο admin. */
@Component({
  selector: 'app-about',
  imports: [RouterLink],
  template: `
    <header class="page-header hero">
      <img class="crest-img" [src]="teamLogo" alt="Σήμα του {{ teamName }}" width="120" height="124" />
      <div class="hero-text">
        <p class="eyebrow-light">Σύλλογος</p>
        <h1>{{ teamName }}</h1>
        <p class="slogan">{{ teamSlogan }}</p>
        @if (auth.isAdmin()) {
          <a class="edit-link" routerLink="/admin/about">Επεξεργασία σελίδας</a>
        }
      </div>
    </header>

    <main class="page-body">
      @if (page.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκε η σελίδα. <button class="link" type="button" (click)="page.reload()">Δοκίμασε ξανά</button></p>
      } @else if (!page.hasValue()) {
        <div class="skeleton" style="min-height: 90px"></div>
        <div class="skeleton" style="min-height: 260px"></div>
      } @else {
        @let about = page.value();
        <!-- Γρήγορα στοιχεία -->
        @if (about.facts.length) {
          <section class="facts" aria-label="Στοιχεία ομάδας">
            @for (f of about.facts; track $index) {
              <div class="card fact">
                <span class="muted small">{{ f.label }}</span>
                <strong>{{ f.value }}</strong>
              </div>
            }
          </section>
        }

        @if (about.intro.length || about.values.length) {
          <div class="cols" [class.single]="!about.intro.length || !about.values.length">
            <!-- Ποιοι είμαστε -->
            @if (about.intro.length) {
              <section class="card block" aria-labelledby="h-who">
                <h2 id="h-who">Ποιοι είμαστε</h2>
                @for (p of about.intro; track $index) {
                  <p class="para">{{ p }}</p>
                }
              </section>
            }

            <!-- Αξίες -->
            @if (about.values.length) {
              <section class="card block" aria-labelledby="h-values">
                <h2 id="h-values">Τι πιστεύουμε</h2>
                <ul class="values">
                  @for (v of about.values; track $index) {
                    <li>
                      <span class="dot" aria-hidden="true"></span>
                      <div><strong>{{ v.title }}</strong>@if (v.text) { <p class="muted">{{ v.text }}</p> }</div>
                    </li>
                  }
                </ul>
              </section>
            }
          </div>
        }

        <!-- Ιστορία -->
        @if (about.history.length) {
          <section class="card block" aria-labelledby="h-history">
            <h2 id="h-history">Η ιστορία μας</h2>
            <ol class="timeline">
              @for (e of about.history; track $index) {
                <li>
                  <span class="year">{{ e.year }}</span>
                  <div class="event">
                    <strong>{{ e.title }}</strong>
                    @if (e.text) { <p class="muted">{{ e.text }}</p> }
                  </div>
                </li>
              }
            </ol>
          </section>
        }

        <!-- Επικοινωνία -->
        @let c = about.contact;
        @if (hasContact(c)) {
          <section class="card block" aria-labelledby="h-contact">
            <h2 id="h-contact">Επικοινωνία</h2>
            <dl class="contact">
              @if (c.phone) {
                <div class="row-c">
                  <dt><svg aria-hidden="true" viewBox="0 0 24 24"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z" /></svg>Τηλέφωνο</dt>
                  <dd><a [href]="'tel:' + telHref(c.phone)">{{ c.phone }}</a></dd>
                </div>
              }
              @if (c.email) {
                <div class="row-c">
                  <dt><svg aria-hidden="true" viewBox="0 0 24 24"><rect x="2" y="4" width="20" height="16" rx="2" /><path d="M22 6l-10 7L2 6" /></svg>Email</dt>
                  <dd><a [href]="'mailto:' + c.email">{{ c.email }}</a></dd>
                </div>
              }
              @if (address(c); as addr) {
                <div class="row-c">
                  <dt><svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 22s7-6.1 7-12a7 7 0 0 0-14 0c0 5.9 7 12 7 12z" /><circle cx="12" cy="10" r="2.5" /></svg>Διεύθυνση</dt>
                  <dd>
                    {{ addr }}
                    <a class="map" [href]="mapUrl(addr)" target="_blank" rel="noopener">Άνοιγμα στον χάρτη ↗</a>
                  </dd>
                </div>
              }
              @if (c.facebookUrl || c.instagramUrl) {
                <div class="row-c">
                  <dt><svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" /><path d="M2 12h20M12 2a15 15 0 0 1 0 20M12 2a15 15 0 0 0 0 20" /></svg>Social</dt>
                  <dd class="social">
                    @if (c.facebookUrl) { <a [href]="c.facebookUrl" target="_blank" rel="noopener">Facebook ↗</a> }
                    @if (c.instagramUrl) { <a [href]="c.instagramUrl" target="_blank" rel="noopener">Instagram ↗</a> }
                  </dd>
                </div>
              }
            </dl>
          </section>
        } @else if (auth.isAdmin()) {
          <section class="card block">
            <h2>Επικοινωνία</h2>
            <p class="muted">Δεν έχουν μπει ακόμα στοιχεία επικοινωνίας. <a routerLink="/admin/about">Συμπλήρωσέ τα</a>.</p>
          </section>
        }
      }
    </main>
  `,
  styles: `
    .hero { flex-direction: row; align-items: center; gap: 28px; padding-top: 36px; padding-bottom: 36px; }
    .crest-img { height: auto; background: #fff; border-radius: 18px; padding: 8px; flex-shrink: 0; box-shadow: 0 8px 24px rgba(0, 0, 0, 0.25); }
    .hero-text { display: flex; flex-direction: column; gap: 6px; }
    .eyebrow-light { color: var(--on-brand-muted); font-size: 13px; font-weight: 800; letter-spacing: 0.08em; text-transform: uppercase; }
    .slogan { color: var(--accent); font-size: 18px; font-weight: 700; font-style: italic; }

    .facts { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
    .fact { display: flex; flex-direction: column; gap: 4px; border-top: 4px solid var(--brand); }
    .fact strong { font-size: 18px; color: var(--brand); }

    .cols { display: grid; grid-template-columns: 3fr 2fr; gap: 12px; align-items: start; }
    .cols.single { grid-template-columns: 1fr; }
    .contact { margin: 0; display: grid; grid-template-columns: 1fr 1fr; gap: 16px 24px; }
    .row-c { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
    .row-c dt { display: flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 700; color: var(--muted); text-transform: uppercase; letter-spacing: 0.04em; }
    .row-c dt svg { width: 18px; height: 18px; fill: none; stroke: var(--brand); stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    .row-c dd { margin: 0; font-size: 16px; font-weight: 600; color: var(--ink); display: flex; flex-direction: column; gap: 4px; overflow-wrap: anywhere; }
    .row-c dd a { color: var(--brand); }
    .row-c .map { font-size: 14px; }
    .social { flex-direction: row !important; gap: 16px !important; flex-wrap: wrap; }
    .edit-link { align-self: flex-start; margin-top: 6px; color: var(--accent); font-weight: 700; font-size: 14px; }
    .link { background: none; border: 0; padding: 0; text-decoration: underline; font-weight: 700; color: inherit; cursor: pointer; }
    .block { display: flex; flex-direction: column; gap: 12px; padding: 22px 24px; }
    h2 { font-size: 20px; font-weight: 800; color: var(--brand); }
    .para { font-size: 16px; line-height: 1.65; color: var(--ink-2); }

    .values { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 14px; }
    .values li { display: flex; gap: 12px; align-items: flex-start; }
    .values p { margin-top: 2px; line-height: 1.5; }
    .dot { width: 12px; height: 12px; border-radius: 50%; background: var(--brand); box-shadow: 0 0 0 4px var(--accent-soft); margin-top: 5px; flex-shrink: 0; }

    .timeline { list-style: none; margin: 0; padding: 0; position: relative; }
    .timeline::before { content: ''; position: absolute; left: 39px; top: 8px; bottom: 8px; width: 2px; background: var(--line); }
    .timeline li { display: flex; gap: 20px; padding: 10px 0; position: relative; }
    .year {
      width: 80px; flex-shrink: 0; text-align: center; position: relative; z-index: 1;
      background: var(--brand); color: #fff; border-radius: 999px; padding: 4px 0;
      font-weight: 800; font-size: 14px; align-self: flex-start;
    }
    .event { display: flex; flex-direction: column; gap: 2px; padding-top: 3px; }
    .event strong { font-size: 16px; }
    .event p { line-height: 1.5; }

    @media (max-width: 767px) {
      .hero { flex-direction: column; text-align: center; gap: 16px; padding-top: 56px; }
      .crest-img { width: 96px; }
      .edit-link { align-self: center; }
      .facts { grid-template-columns: 1fr 1fr; }
      .cols { grid-template-columns: 1fr; }
      .contact { grid-template-columns: 1fr; }
      .block { padding: 18px 16px; }
    }
  `,
})
export class About {
  protected readonly auth = inject(AuthService);
  protected readonly page = httpResource<AboutData>(() => URLS.about);
  protected readonly teamName = TEAM_NAME;
  protected readonly teamSlogan = TEAM_SLOGAN;
  protected readonly teamLogo = TEAM_LOGO;

  protected hasContact(c: TeamContact): boolean {
    return !!(c.phone || c.email || this.address(c) || c.facebookUrl || c.instagramUrl);
  }

  /** «Ηλέκτρας 5, 16674 Γλυφάδα» από όσα πεδία υπάρχουν. */
  protected address(c: TeamContact): string {
    const town = [c.postalCode, c.city].filter(Boolean).join(' ');
    return [c.street, town].filter(Boolean).join(', ');
  }

  /** Για το tel: κρατάμε μόνο + και ψηφία. */
  protected telHref(phone: string): string {
    return phone.replace(/[^+0-9]/g, '');
  }

  protected mapUrl(address: string): string {
    return 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(address);
  }
}
