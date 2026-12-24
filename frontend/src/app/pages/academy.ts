import { httpResource } from '@angular/common/http';
import { Component, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { initials, posted } from '../core/format';
import { Academy as AcademyData, AcademyGroup, AcademyMatch, Announcement, WEEKDAYS } from '../core/models';
import { AcademyMatchRow } from './academy-match';

/**
 * Η ακαδημία: τμήματα, πρόγραμμα προπονήσεων, προπονητές, αγώνες και νέα.
 * Κανένα στοιχείο των παιδιών (ονόματα, φωτογραφίες, συνθέσεις). Οι εγγραφές γίνονται
 * σε άλλο σύστημα: εδώ μόνο ο σύνδεσμος.
 */
@Component({
  selector: 'app-academy',
  imports: [RouterLink, AcademyMatchRow],
  template: `
    <header class="page-header">
      <h1>Ακαδημία</h1>
      @if (data.value(); as d) {
        @if (d.intro) { <p class="intro">{{ d.intro }}</p> }
        @if (d.registrationUrl || d.contactPhone || d.contactEmail) {
          <div class="cta">
            @if (d.registrationUrl) {
              <a class="btn reg" [href]="d.registrationUrl" target="_blank" rel="noopener"
                 aria-label="Εγγραφές ακαδημίας (ανοίγει σε νέα καρτέλα)">Εγγραφές</a>
            }
            @if (d.contactPhone) { <a class="contact" [href]="tel(d.contactPhone)">{{ d.contactPhone }}</a> }
            @if (d.contactEmail) { <a class="contact" [href]="'mailto:' + d.contactEmail">{{ d.contactEmail }}</a> }
          </div>
        }
      }
    </header>

    <main class="page-body">
      @if (data.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκε η ακαδημία. <button class="link" type="button" (click)="data.reload()">Δοκίμασε ξανά</button></p>
      } @else if (!data.hasValue()) {
        <div class="skeleton"></div><div class="skeleton"></div><div class="skeleton"></div>
      } @else {
        @let d = data.value();

        @if (d.groups.length) {
          <section aria-labelledby="h-groups">
            <h2 class="eyebrow" id="h-groups">Τμήματα</h2>
            <div class="grid">
              @for (g of d.groups; track g.id) {
                <article class="card group">
                  <h3 class="gname">{{ g.name }}</h3>
                  @if (g.birthYears) { <p class="muted small strong">Γεννημένοι {{ g.birthYears }}</p> }
                  @if (g.description) { <p class="desc">{{ g.description }}</p> }
                  @if (g.coaches.length) {
                    <p class="small"><span class="muted">Προπονητές:</span> {{ coachNames(g) }}</p>
                  }
                  @if (g.sessions.length) {
                    <table class="hours">
                      <caption class="sr-only">Ώρες προπονήσεων {{ g.name }}</caption>
                      <tbody>
                        @for (s of g.sessions; track $index) {
                          <tr><th scope="row">{{ s.dayLabel }}</th><td>{{ s.start }}–{{ s.end }}</td><td class="muted">{{ s.venue }}</td></tr>
                        }
                      </tbody>
                    </table>
                  }
                </article>
              }
            </div>
          </section>
        }

        @if (week().length) {
          <section aria-labelledby="h-week">
            <h2 class="eyebrow" id="h-week">Πρόγραμμα εβδομάδας</h2>
            <div class="week">
              @for (day of week(); track day.label) {
                <div class="card day">
                  <h3>{{ day.label }}</h3>
                  <ul>
                    @for (s of day.items; track $index) {
                      <li><strong>{{ s.start }}–{{ s.end }}</strong> · {{ s.group }}@if (s.venue) { <span class="muted"> · {{ s.venue }}</span> }</li>
                    }
                  </ul>
                </div>
              }
            </div>
          </section>
        }

        @if (d.coaches.length) {
          <section aria-labelledby="h-coaches">
            <h2 class="eyebrow" id="h-coaches">Προπονητές</h2>
            <div class="grid">
              @for (c of d.coaches; track c.id) {
                <div class="card coach">
                  @if (c.photoUrl) { <img class="pic" [src]="c.photoUrl" alt="" /> }
                  @else { <span class="pic ini" aria-hidden="true">{{ initials(c.fullName) }}</span> }
                  <div>
                    <p class="strong">{{ c.fullName }}</p>
                    @if (c.role) { <p class="muted small">{{ c.role }}</p> }
                    @if (c.groupNames.length) { <p class="muted small">{{ c.groupNames.join(' · ') }}</p> }
                  </div>
                </div>
              }
            </div>
          </section>
        }

        @if (d.upcoming.length || d.results.length) {
          <section aria-labelledby="h-matches">
            <div class="section-title">
              <h2 class="eyebrow" id="h-matches">Αγώνες</h2>
              <button class="more" type="button" (click)="showAll.set(!showAll())" [attr.aria-expanded]="showAll()">
                {{ showAll() ? 'Λιγότεροι' : 'Όλοι οι αγώνες' }}
              </button>
            </div>
            @if (showAll()) {
              <div class="field filter">
                <label for="ag">Τμήμα</label>
                <select id="ag" class="input" [value]="groupFilter() ?? ''" (change)="setFilter($event)">
                  <option value="">Όλα τα τμήματα</option>
                  @for (g of d.groups; track g.id) { <option [value]="g.id">{{ g.name }}</option> }
                </select>
              </div>
              @if (all.error()) {
                <p class="error-box" role="alert">Δεν φορτώθηκαν οι αγώνες.</p>
              } @else if (!all.hasValue()) {
                <div class="skeleton"></div>
              } @else {
                <div class="grid two">
                  @for (m of all.value(); track m.id) { <app-academy-match [match]="m" /> }
                  @empty { <p class="empty">Δεν υπάρχουν αγώνες.</p> }
                </div>
              }
            } @else {
              <div class="cols">
                @if (d.upcoming.length) { <div class="list"><h3 class="sub">Επόμενοι</h3>@for (m of d.upcoming; track m.id) { <app-academy-match [match]="m" /> }</div> }
                @if (d.results.length) { <div class="list"><h3 class="sub">Αποτελέσματα</h3>@for (m of d.results; track m.id) { <app-academy-match [match]="m" /> }</div> }
              </div>
            }
          </section>
        }

        @if (latestNews().length) {
          <section aria-labelledby="h-news">
            <div class="section-title">
              <h2 class="eyebrow" id="h-news">Νέα ακαδημίας</h2>
              <a routerLink="/news" [queryParams]="{ section: 'academy' }">Όλα τα νέα</a>
            </div>
            <div class="list">
              @for (a of latestNews(); track a.id) {
                <a class="card card-link" routerLink="/news" [queryParams]="{ section: 'academy' }">
                  <span class="muted small">{{ posted(a.createdAt) }}</span>
                  <p class="strong">{{ a.title }}</p>
                </a>
              }
            </div>
          </section>
        }

        @if (!d.groups.length && !d.coaches.length && !d.upcoming.length && !d.results.length && !latestNews().length) {
          <p class="empty">Σύντομα εδώ τα τμήματα και το πρόγραμμα της ακαδημίας.</p>
        }
      }
    </main>
  `,
  styles: `
    .intro { color: var(--on-brand-muted); font-size: 15px; line-height: 1.5; max-width: 720px; white-space: pre-line; }
    .cta { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 16px; margin-top: 10px; }
    .reg { background: var(--accent); color: var(--ink); text-decoration: none; padding: 0 24px; }
    .contact { color: #fff; font-weight: 600; min-height: 44px; display: inline-flex; align-items: center; }
    section { display: flex; flex-direction: column; gap: 10px; margin-top: 8px; }
    .grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
    .grid.two, .cols { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; align-items: start; }
    .list { display: flex; flex-direction: column; gap: 8px; }
    .group { display: flex; flex-direction: column; gap: 6px; }
    .gname { font-size: 28px; font-weight: 900; color: var(--brand); }
    .desc { font-size: 14px; color: var(--ink-2); }
    .strong { font-weight: 700; }
    .hours { border-collapse: collapse; font-size: 14px; margin-top: 4px; }
    .hours th, .hours td { text-align: left; padding: 6px 8px 6px 0; border-top: 1px solid var(--line); vertical-align: top; }
    .week { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 10px; }
    .day h3 { font-size: 15px; font-weight: 800; color: var(--brand); margin-bottom: 6px; }
    .day ul { margin: 0; padding: 0; list-style: none; display: flex; flex-direction: column; gap: 6px; font-size: 14px; }
    .coach { display: flex; gap: 12px; align-items: center; }
    .pic { width: 56px; height: 56px; border-radius: 50%; flex-shrink: 0; object-fit: cover; }
    .ini { background: var(--brand); color: var(--accent); font-weight: 800; display: flex; align-items: center; justify-content: center; }
    .sub { font-size: 15px; font-weight: 800; }
    .more, .link { background: none; border: 0; padding: 0; color: var(--brand); font-weight: 700; cursor: pointer; min-height: 44px; }
    .link { color: inherit; text-decoration: underline; min-height: 0; }
    .filter { max-width: 280px; }
    @media (max-width: 1023px) { .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (max-width: 767px) {
      .grid, .grid.two, .cols { grid-template-columns: minmax(0, 1fr); }
      .week { grid-template-columns: minmax(0, 1fr); }
    }
  `,
})
export class Academy {
  protected readonly data = httpResource<AcademyData>(() => URLS.academy);
  protected readonly news = httpResource<Announcement[]>(() => URLS.academyNews);

  protected readonly showAll = signal(false);
  protected readonly groupFilter = signal<string | null>(null);
  /** Όλοι οι αγώνες: φορτώνονται μόνο όταν ανοίξει η λίστα. */
  protected readonly all = httpResource<AcademyMatch[]>(() =>
    this.showAll() ? URLS.academyMatches(this.groupFilter()) : undefined,
  );

  protected readonly latestNews = computed(() => (this.news.value() ?? []).slice(0, 3));

  /** Όλες οι προπονήσεις ανά ημέρα (Δευτέρα → Κυριακή)· οι μέρες χωρίς προπόνηση δεν εμφανίζονται. */
  protected readonly week = computed(() => {
    const groups = this.data.value()?.groups ?? [];
    return WEEKDAYS.map((d) => ({
      label: d.label,
      items: groups
        .flatMap((g) => g.sessions.filter((s) => s.day === d.value).map((s) => ({ ...s, group: g.name })))
        .sort((a, b) => a.start.localeCompare(b.start)),
    })).filter((d) => d.items.length);
  });

  protected readonly initials = initials;
  protected readonly posted = posted;

  /** «Νίκος Α., Μαρία Β.» */
  protected coachNames(g: AcademyGroup): string {
    return g.coaches.map((c) => c.fullName).join(', ');
  }

  /** «210 123 4567» → «tel:2101234567» */
  protected tel(phone: string): string {
    return 'tel:' + phone.replace(/[^+\d]/g, '');
  }

  protected setFilter(e: Event): void {
    this.groupFilter.set((e.target as HTMLSelectElement).value || null);
  }
}
