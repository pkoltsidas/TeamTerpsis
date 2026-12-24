import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { AuthDialogService } from '../core/auth-dialog.service';
import { AuthService } from '../core/auth.service';
import { TEAM_NAME, TEAM_SLOGAN } from '../core/config';
import { OUTCOME_LABEL, daysUntil, matchDay, opponent, posted, score, time } from '../core/format';
import { Home as HomeData } from '../core/models';
import { Crest } from '../shared/crest';

@Component({
  selector: 'app-home',
  imports: [RouterLink, Crest],
  template: `
    <header class="top">
      <div class="hero-text">
        @if (auth.isLoggedIn() && auth.firstName()) {
          <p class="hello">Καλώς ήρθες, {{ auth.firstName() }}</p>
        }
        <h1 class="team" [attr.aria-label]="teamName">
          <span class="t-main" aria-hidden="true">ΑΟ ΤΕΡΨΙΘΕΑ</span>
          <span class="t-place" aria-hidden="true">ΓΛΥΦΑΔΑΣ</span>
        </h1>
        <p class="slogan">{{ teamSlogan }}</p>
      </div>
    </header>

    <main class="content">
      <!-- Μόνο για επισκέπτες: πρόσκληση για εγγραφή -->
      @if (!auth.isLoggedIn()) {
        <section class="card join" aria-labelledby="h-join">
          <h2 id="h-join">Γίνε μέλος της Τερψιθέας</h2>
          <ul>
            <li>Συνδρομή μέλους: στηρίζεις την ομάδα της γειτονιάς σου.</li>
            <li>Πόντοι από κάθε γκολ του αγαπημένου σου παίκτη.</li>
            <li>Δώρα του συλλόγου με τους πόντους σου.</li>
          </ul>
          <button type="button" class="btn btn-primary" (click)="authDialog.open('register', '/account?tab=rewards')">Εγγραφή</button>
        </section>
      }

      <!-- Η Ακαδημία (στο κινητό δεν είναι στο κάτω μενού: ανοίγει από εδώ) -->
      <a class="card card-link academy-link" routerLink="/academy">
        <span><strong>Ακαδημία Τερψιθέας</strong><span class="muted"> · Τμήματα, πρόγραμμα, αποτελέσματα</span></span>
        <span class="arrow" aria-hidden="true">→</span>
      </a>

      @if (home.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκαν τα δεδομένα. <button class="link" type="button" (click)="home.reload()">Δοκίμασε ξανά</button></p>
      } @else if (!home.hasValue()) {
        <div class="skeleton" style="min-height: 190px"></div>
        <div class="skeleton" style="min-height: 120px"></div>
      } @else {
        @let d = home.value();

        <!-- Επόμενος αγώνας -->
        <section class="next card">
          @if (d.nextMatch; as m) {
            <div class="next-head">
              <span class="eyebrow">Επόμενος αγώνας</span>
              <span class="badge badge-accent">{{ daysUntil(m.kickoff) }}</span>
            </div>
            <div class="vs">
              <div class="side"><app-crest [team]="m.homeTeam" [size]="52" /><span>{{ m.homeTeam.name }}</span></div>
              <div class="when"><strong>{{ time(m.kickoff) }}</strong><span class="muted small">{{ matchDay(m.kickoff) }}</span></div>
              <div class="side"><app-crest [team]="m.awayTeam" [size]="52" /><span>{{ m.awayTeam.name }}</span></div>
            </div>
            <p class="muted small center">
              {{ m.venue || 'Γήπεδο: θα ανακοινωθεί' }}@if (m.round) { · {{ m.round }}η αγωνιστική }
              @if (m.status === 'POSTPONED') { · <strong>Αναβλήθηκε</strong> }
            </p>
          } @else {
            <span class="eyebrow">Επόμενος αγώνας</span>
            <p class="muted" style="margin-top: 8px">Δεν υπάρχει προγραμματισμένος αγώνας.</p>
          }
        </section>

        <!-- Τελευταίο αποτέλεσμα + βαθμολογία -->
        <div class="duo">
          <a class="card card-link" [routerLink]="d.lastResult ? ['/matches', d.lastResult.id] : '/matches'">
            <span class="muted small strong">Τελευταίο αποτέλεσμα</span>
            @if (d.lastResult; as r) {
              <div class="big">{{ score(r) }}</div>
              <div class="muted small">με {{ opponent(r) }}</div>
              @if (r.outcome) {
                <span class="badge" [class]="'badge-' + r.outcome">{{ outcomeLabel[r.outcome] }}</span>
              }
            } @else {
              <div class="muted small" style="margin-top: 8px">Δεν έχουμε παίξει ακόμα.</div>
            }
          </a>
          <a class="card card-link dark" routerLink="/standings">
            <span class="small strong on-brand">Βαθμολογία</span>
            @if (d.ourStanding; as s) {
              <div class="big accent">{{ s.position }}η θέση</div>
              <div class="small on-brand">{{ s.points }} βαθμοί · {{ s.played }} αγ.</div>
            } @else {
              <div class="small on-brand" style="margin-top: 8px">Δεν υπάρχει ακόμα.</div>
            }
            <span class="small strong">Όλος ο πίνακας →</span>
          </a>
        </div>

        <!-- Ανακοινώσεις -->
        <div class="section-title">
          <h2>Ανακοινώσεις</h2>
          <a routerLink="/news">Όλες</a>
        </div>
        @for (a of d.latestAnnouncements; track a.id) {
          <a class="card card-link news" routerLink="/news">
            <span class="muted small">{{ a.pinned ? 'Καρφιτσωμένη · ' : '' }}{{ posted(a.createdAt) }}</span>
            <span class="title">{{ a.title }}</span>
          </a>
        } @empty {
          <p class="empty">Δεν υπάρχουν ανακοινώσεις ακόμα.</p>
        }
      }
    </main>
  `,
  styles: `
    .top {
      background: var(--brand);
      padding: calc(28px + env(safe-area-inset-top)) var(--gutter) 72px;
      display: flex;
      align-items: center;
      justify-content: center;
      text-align: center;
      gap: 12px;
    }
    /* Όνομα ομάδας και σύνθημα στο κέντρο, με γαλάζια γραμμή κάτω από το «ΑΟ ΤΕΡΨΙΘΕΑ». */
    .hello { color: var(--on-brand-muted); font-size: 14px; margin-bottom: 10px; }
    .team { display: inline-flex; flex-direction: column; line-height: 1.05; margin: 0; }
    .t-main { color: #fff; font-size: 32px; font-weight: 900; letter-spacing: 0.05em; padding-bottom: 5px; border-bottom: 2px solid var(--accent); }
    .t-place { color: var(--on-brand-muted); font-size: 13px; font-weight: 600; letter-spacing: 0.34em; padding-top: 5px; }
    .slogan { color: var(--accent); font-size: 16px; font-weight: 600; font-style: italic; margin-top: 12px; }
    /* Κινητό: το padding-top κρατά το όνομα κάτω από το κουμπί «Σύνδεση» / avatar πάνω δεξιά. */
    @media (max-width: 479px) {
      .top { padding-top: calc(60px + env(safe-area-inset-top)); }
      .t-main { font-size: 24px; }
      .t-place { font-size: 11px; }
      .slogan { font-size: 14px; }
    }
    .content {
      margin-top: -56px;
      padding: 0 var(--gutter) var(--bottom-space);
      display: flex;
      flex-direction: column;
      gap: 14px;
    }
    .next { padding: 18px; box-shadow: 0 6px 20px rgba(10, 42, 92, 0.14); }
    .next-head { display: flex; justify-content: space-between; align-items: center; }
    .vs { display: flex; align-items: center; justify-content: space-between; margin: 16px 0 12px; }
    .side { width: 110px; display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 14px; font-weight: 700; text-align: center; }
    .when { display: flex; flex-direction: column; align-items: center; }
    .when strong { font-size: 26px; font-weight: 800; }
    .center { text-align: center; }
    .duo { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    @media (min-width: 768px) {
      .next { padding: 24px 32px; }
      .vs { justify-content: center; gap: 64px; }
      .side { width: 180px; font-size: 16px; }
    }
    .duo .card { display: flex; flex-direction: column; gap: 4px; align-items: flex-start; }
    .dark { background: var(--brand); color: #fff; }
    .strong { font-weight: 600; }
    .on-brand { color: var(--on-brand-muted); }
    .big { font-size: 22px; font-weight: 800; margin-top: 4px; }
    .accent { color: var(--accent); }
    .news { display: flex; flex-direction: column; gap: 4px; }
    .news .title { font-size: 15px; font-weight: 700; }
    .join { padding: 20px; display: flex; flex-direction: column; align-items: flex-start; gap: 12px; box-shadow: 0 6px 20px rgba(10, 42, 92, 0.14); }
    .join h2 { font-size: 19px; font-weight: 800; }
    .join ul { margin: 0; padding-left: 20px; display: flex; flex-direction: column; gap: 4px; color: var(--ink-2); font-size: 15px; }
    @media (min-width: 768px) { .join { padding: 24px 32px; } }
    .academy-link { display: flex; align-items: center; justify-content: space-between; gap: 12px; font-size: 15px; }
    .academy-link .arrow { color: var(--brand); font-weight: 800; font-size: 18px; }
    .link { background: none; border: 0; padding: 0; text-decoration: underline; font-weight: 700; color: inherit; cursor: pointer; }
  `,
})
export class Home {
  protected readonly auth = inject(AuthService);
  protected readonly authDialog = inject(AuthDialogService);
  protected readonly teamName = TEAM_NAME;
  protected readonly teamSlogan = TEAM_SLOGAN;
  protected readonly home = httpResource<HomeData>(() => URLS.home);

  protected readonly outcomeLabel = OUTCOME_LABEL;
  protected readonly daysUntil = daysUntil;
  protected readonly matchDay = matchDay;
  protected readonly time = time;
  protected readonly score = score;
  protected readonly opponent = opponent;
  protected readonly posted = posted;
}
