import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { TEAM_LOGO, TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { About as AboutData } from '../core/models';

/**
 * «Σύλλογος»: περιγραφή, ιστορία και αξίες. Τα κείμενα έρχονται από τον server και τα αλλάζει ο admin.
 * Η επικοινωνία δεν είναι εδώ: φαίνεται στο footer κάθε σελίδας (site-footer.ts).
 */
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
      <!-- Η Ακαδημία (στο κινητό δεν είναι στο κάτω μενού: ανοίγει από εδώ) -->
      <a class="card card-link academy-link" routerLink="/academy">
        <span><strong>Ακαδημία Τερψιθέας</strong><span class="muted"> · Τμήματα, πρόγραμμα, αποτελέσματα</span></span>
        <span class="arrow" aria-hidden="true">→</span>
      </a>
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
    .edit-link { align-self: flex-start; margin-top: 6px; color: var(--accent); font-weight: 700; font-size: 14px; }
    .academy-link { display: flex; align-items: center; justify-content: space-between; gap: 12px; font-size: 15px; }
    .academy-link .arrow { color: var(--brand); font-weight: 800; font-size: 18px; }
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
}
