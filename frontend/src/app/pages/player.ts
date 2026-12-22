import { httpResource } from '@angular/common/http';
import { Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { OUTCOME_LABEL, initials, shortDate } from '../core/format';
import { Match, PlayerProfile } from '../core/models';

/** Η σελίδα ενός παίκτη: στοιχεία, σύνολα σεζόν και αγώνας-αγώνας. */
@Component({
  selector: 'app-player',
  imports: [RouterLink],
  template: `
    <header class="page-header">
      <a class="back" routerLink="/roster">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M15 18l-6-6 6-6" /></svg>
        Ρόστερ
      </a>
      @if (profile.value(); as d) {
        @let p = d.player;
        <div class="hero">
          @if (p.photoUrl) {
            <img class="photo" [src]="p.photoUrl" alt="" />
          } @else {
            <!-- Χωρίς φωτογραφία: τα αρχικά του (το νούμερο φανέλας είναι στις λεπτομέρειες, δίπλα) -->
            <span class="big-no" aria-hidden="true">{{ initials(p.fullName) }}</span>
          }
          <div class="who">
            <h1>{{ p.fullName }}</h1>
            <p class="sub">
              {{ p.positionLabel }}@if (p.shirtNumber) { · #{{ p.shirtNumber }} }@if (p.age !== null) { · {{ p.age }} ετών }
            </p>
            @if (!p.active) { <span class="badge badge-muted">Δεν είναι πια στην ομάδα</span> }
          </div>
        </div>
      } @else {
        <h1>Παίκτης</h1>
      }
    </header>

    <main class="page-body">
      @if (profile.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκε ο παίκτης. <button class="link" type="button" (click)="profile.reload()">Δοκίμασε ξανά</button></p>
      } @else if (!profile.hasValue()) {
        <div class="skeleton" style="min-height: 110px"></div>
        <div class="skeleton" style="min-height: 220px"></div>
      } @else {
        @let d = profile.value();

        @if (d.player.bio) {
          <section class="card">
            <h2>Λίγα λόγια</h2>
            <p class="bio">{{ d.player.bio }}</p>
          </section>
        }

        <!-- Σύνολα σεζόν -->
        <section aria-labelledby="h-season">
          <h2 id="h-season" class="eyebrow">Σεζόν</h2>
          <dl class="tiles">
            <div class="card tile"><dt>Συμμετοχές</dt><dd>{{ d.totals.appearances }}</dd><span class="muted small">{{ d.totals.starts }} βασικός · {{ d.totals.appearances - d.totals.starts }} αλλαγή</span></div>
            <div class="card tile"><dt>Λεπτά</dt><dd>{{ d.totals.minutes }}'</dd></div>
            <div class="card tile accent"><dt>Γκολ</dt><dd>{{ d.totals.goals }}</dd></div>
            <div class="card tile"><dt>Ασίστ</dt><dd>{{ d.totals.assists }}</dd></div>
            <div class="card tile"><dt><span class="card-icon yellow" aria-hidden="true"></span>Κίτρινες</dt><dd>{{ d.totals.yellowCards }}</dd></div>
            <div class="card tile"><dt><span class="card-icon red" aria-hidden="true"></span>Κόκκινες</dt><dd>{{ d.totals.redCards }}</dd></div>
          </dl>
        </section>

        <!-- Αγώνας-αγώνας -->
        <section class="card" aria-labelledby="h-games">
          <h2 id="h-games">Αγώνες</h2>
          @for (l of d.matches; track l.match.id) {
            <a class="game" [routerLink]="['/matches', l.match.id]">
              <div class="game-main">
                <span class="muted small">{{ shortDate(l.match.kickoff) }}@if (l.match.round) { · {{ l.match.round }}η }</span>
                <span class="vs">{{ opponentLine(l.match) }}</span>
                <span class="muted small">{{ l.started ? 'Βασικός' : 'Αλλαγή' }} · {{ l.minutes }}'</span>
              </div>
              <div class="game-side">
                <span class="score" [class]="'score badge-' + (l.match.outcome ?? 'DRAW')"
                      [attr.title]="l.match.outcome ? outcomeLabel[l.match.outcome] : null">{{ l.match.homeScore }}–{{ l.match.awayScore }}</span>
                <span class="marks">
                  @if (l.goals) { <span class="mark">⚽ {{ l.goals }}</span> }
                  @if (l.assists) { <span class="mark">🅰 {{ l.assists }}</span> }
                  @if (l.yellowCards) { <span class="mark"><span class="card-icon yellow" aria-hidden="true"></span><span class="sr-only">κίτρινη</span></span> }
                  @if (l.redCards) { <span class="mark"><span class="card-icon red" aria-hidden="true"></span><span class="sr-only">κόκκινη</span></span> }
                </span>
              </div>
            </a>
          } @empty {
            <p class="muted">Δεν έχει συμμετοχές σε ολοκληρωμένους αγώνες ακόμα.</p>
          }
        </section>
      }
    </main>
  `,
  styles: `
    .back { display: inline-flex; align-items: center; gap: 4px; color: var(--on-brand-muted); font-weight: 600; font-size: 14px; text-decoration: none; align-self: flex-start; min-height: 44px; }
    .back svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 2; }
    .hero { display: flex; align-items: center; gap: 18px; margin-top: 6px; }
    .photo, .big-no { width: 84px; height: 84px; border-radius: 20px; flex-shrink: 0; }
    .photo { object-fit: cover; border: 3px solid #fff; }
    .big-no { background: var(--accent); color: var(--brand-dark); font-size: 30px; font-weight: 800; letter-spacing: 0.02em; display: flex; align-items: center; justify-content: center; }
    .who { display: flex; flex-direction: column; gap: 4px; align-items: flex-start; min-width: 0; }
    .who h1 { max-width: 100%; overflow-wrap: anywhere; hyphens: auto; }

    h2 { font-size: 17px; font-weight: 800; margin-bottom: 8px; }
    .bio { line-height: 1.6; color: var(--ink-2); white-space: pre-line; }

    .tiles { margin: 8px 0 0; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
    .tile { display: flex; flex-direction: column; gap: 2px; }
    .tile dt { font-size: 12px; font-weight: 700; color: var(--muted); text-transform: uppercase; letter-spacing: 0.04em; display: flex; flex-wrap: wrap; align-items: center; gap: 2px 6px; min-width: 0; overflow-wrap: anywhere; hyphens: auto; }
    .tile dd { margin: 0; font-size: 26px; font-weight: 800; color: var(--ink); }
    .tile.accent { background: var(--brand); }
    .tile.accent dt, .tile.accent dd { color: #fff; }
    @media (max-width: 399px) { .tiles { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (min-width: 768px) { .tiles { grid-template-columns: repeat(6, minmax(0, 1fr)); } }

    .game { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 12px 0; border-bottom: 1px solid var(--line); color: inherit; text-decoration: none; }
    .game:last-child { border-bottom: 0; }
    .game:hover .vs { text-decoration: underline; }
    .game-main { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
    .vs { font-weight: 700; }
    .game-side { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; flex-shrink: 0; }
    .score { border-radius: 8px; padding: 4px 10px; font-weight: 800; }
    .marks { display: flex; gap: 8px; font-size: 13px; font-weight: 700; }
    .mark { display: inline-flex; align-items: center; gap: 2px; }
    .card-icon { width: 10px; height: 14px; border-radius: 2px; display: inline-block; }
    .card-icon.yellow { background: #f2c200; }
    .card-icon.red { background: #d3261b; }
    .link { background: none; border: 0; padding: 0; text-decoration: underline; font-weight: 700; color: inherit; cursor: pointer; }
  `,
})
export class PlayerPage {
  /** Από το URL /roster/:id */
  readonly id = input.required<string>();

  private readonly auth = inject(AuthService);

  /**
   * Η ηλικία φαίνεται μόνο στα μέλη (ο server την κρύβει από επισκέπτες): με σύνδεση ή αποσύνδεση
   * πάνω σε αυτή τη σελίδα ξαναφορτώνεται, χωρίς να χρειαστεί ανανέωση.
   */
  protected readonly profile = httpResource<PlayerProfile>(() => {
    this.auth.token();
    return URLS.player(this.id());
  });

  protected readonly outcomeLabel = OUTCOME_LABEL;
  protected readonly shortDate = shortDate;
  protected readonly initials = initials;

  /** «εντός με Ομάδα Β» / «εκτός με Ομάδα Β» */
  protected opponentLine(m: Match): string {
    return m.homeTeam.ourTeam ? `εντός με ${m.awayTeam.name}` : `εκτός με ${m.homeTeam.name}`;
  }

}
