import { httpResource } from '@angular/common/http';
import { Location } from '@angular/common';
import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { OUTCOME_LABEL, matchDay, time } from '../core/format';
import { MatchDetails } from '../core/models';
import { Crest } from '../shared/crest';

/** Ένας αγώνας: σκορ, γεγονότα (γκολ, κάρτες, αλλαγές) και η σύνθεσή μας. */
@Component({
  selector: 'app-match-detail',
  imports: [RouterLink, Crest],
  template: `
    <header class="page-header">
      <a class="back" routerLink="/matches" (click)="back($event)">
        <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M15 18l-6-6 6-6" /></svg>
        Αγώνες
      </a>
      @if (details.value(); as d) {
        @let m = d.match;
        <p class="sub center">
          {{ matchDay(m.kickoff) }} · {{ time(m.kickoff) }}@if (m.round) { · {{ m.round }}η αγωνιστική }
        </p>
        <div class="scoreboard">
          <div class="side">
            <app-crest [team]="m.homeTeam" [size]="56" />
            <span [class.ours]="m.homeTeam.ourTeam">{{ m.homeTeam.name }}</span>
          </div>
          @if (m.status === 'FINISHED') {
            <div class="score" [attr.aria-label]="'Τελικό σκορ ' + m.homeScore + ' – ' + m.awayScore">{{ m.homeScore }} – {{ m.awayScore }}</div>
          } @else if (m.status === 'POSTPONED') {
            <div class="pending">Αναβλήθηκε</div>
          } @else {
            <div class="pending">{{ time(m.kickoff) }}</div>
          }
          <div class="side">
            <app-crest [team]="m.awayTeam" [size]="56" />
            <span [class.ours]="m.awayTeam.ourTeam">{{ m.awayTeam.name }}</span>
          </div>
        </div>
        @if (m.outcome) {
          <p class="center"><span class="badge" [class]="'badge-' + m.outcome">{{ outcomeLabel[m.outcome] }}</span></p>
        }
        @if (m.venue) { <p class="sub center">{{ m.venue }}</p> }
      } @else {
        <h1>Αγώνας</h1>
      }
    </header>

    <main class="page-body">
      @if (details.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκε ο αγώνας. <button class="link" type="button" (click)="details.reload()">Δοκίμασε ξανά</button></p>
      } @else if (!details.hasValue()) {
        <div class="skeleton" style="min-height: 220px"></div>
        <div class="skeleton" style="min-height: 260px"></div>
      } @else {
        @let d = details.value();

        <!-- Γεγονότα: καταχωρίζονται μόνο στους δικούς μας αγώνες -->
        @if (d.match.homeTeam.ourTeam || d.match.awayTeam.ourTeam) {
        <section class="card">
          <h2>Εξέλιξη αγώνα</h2>
          @if (d.events.length === 0) {
            <p class="muted empty-line">
              {{ d.match.status === 'FINISHED' ? 'Δεν έχουν καταχωριστεί γκολ ή αλλαγές.' : 'Ο αγώνας δεν έχει παιχτεί ακόμα.' }}
            </p>
          } @else {
            <ol class="timeline">
              @for (e of d.events; track e.id) {
                <li [class.away]="!e.homeTeam">
                  <span class="minute">{{ e.minute }}'</span>
                  <span class="icon" [class]="'icon ' + e.type" [attr.title]="e.typeLabel" aria-hidden="true"></span>
                  <span class="what">
                    <span class="sr-only">{{ e.typeLabel }}, {{ e.homeTeam ? d.match.homeTeam.name : d.match.awayTeam.name }}:</span>
                    @if (e.type === 'SUBSTITUTION') {
                      <span class="in">↑ {{ e.playerName }}</span>
                      <span class="out muted small">↓ {{ e.otherPlayerName }}</span>
                    } @else {
                      <strong>{{ e.playerName || 'Άγνωστος' }}</strong>
                      @if (e.type === 'PENALTY_GOAL') { <span class="muted small"> (πέναλτι)</span> }
                      @if (e.type === 'OWN_GOAL') { <span class="muted small"> (αυτογκόλ)</span> }
                      @if (e.type === 'PENALTY_SAVED') { <span class="muted small"> (απέκρουσε πέναλτι)</span> }
                      @if (e.otherPlayerName) { <span class="muted small">ασίστ: {{ e.otherPlayerName }}</span> }
                    }
                  </span>
                </li>
              }
            </ol>
          }
        </section>

        }

        <!-- Σύνθεση -->
        @if (d.starters.length || d.bench.length) {
          <section class="card">
            <h2>Σύνθεση {{ ourName() }}</h2>
            <h3>Βασικοί ({{ d.starters.length }})</h3>
            <ul class="lineup">
              @for (p of d.starters; track p.playerId) {
                <li><span class="num">{{ p.number ?? p.shirtNumber ?? '–' }}</span><span class="name">{{ p.fullName }}</span><span class="muted small">{{ p.positionLabel }}</span></li>
              }
            </ul>
            @if (d.bench.length) {
              <h3>Αναπληρωματικοί ({{ d.bench.length }})</h3>
              <ul class="lineup">
                @for (p of d.bench; track p.playerId) {
                  <li><span class="num">{{ p.number ?? p.shirtNumber ?? '–' }}</span><span class="name">{{ p.fullName }}</span><span class="muted small">{{ p.positionLabel }}</span></li>
                }
              </ul>
            }
          </section>
        } @else if (d.match.homeTeam.ourTeam || d.match.awayTeam.ourTeam) {
          <section class="card">
            <h2>Σύνθεση</h2>
            <p class="muted empty-line">Η σύνθεση δεν έχει ανακοινωθεί.</p>
          </section>
        }
      }
    </main>
  `,
  styles: `
    .back { display: inline-flex; align-items: center; gap: 4px; color: var(--on-brand-muted); font-weight: 600; font-size: 14px; text-decoration: none; align-self: flex-start; min-height: 44px; }
    .back svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 2; }
    .center { text-align: center; }
    .scoreboard { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; gap: 12px; margin: 12px 0 6px; }
    .side { display: flex; flex-direction: column; align-items: center; gap: 8px; text-align: center; font-weight: 600; font-size: 15px; }
    .side .ours { font-weight: 800; }
    .score { font-size: 40px; font-weight: 800; white-space: nowrap; }
    .pending { font-size: 22px; font-weight: 800; color: var(--accent); white-space: nowrap; }

    h2 { font-size: 17px; font-weight: 800; margin-bottom: 10px; }
    h3 { font-size: 13px; font-weight: 700; color: var(--muted); margin: 14px 0 6px; text-transform: uppercase; letter-spacing: 0.04em; }
    .empty-line { padding: 4px 0; }

    .timeline { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; }
    .timeline li { display: flex; align-items: center; gap: 10px; padding: 10px 0; border-bottom: 1px solid var(--line); }
    .timeline li:last-child { border-bottom: 0; }
    .timeline li.away { flex-direction: row-reverse; text-align: right; }
    .minute { font-weight: 800; min-width: 36px; color: var(--brand); }
    .what { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
    .in { font-weight: 700; color: var(--win-fg); }

    .icon { flex-shrink: 0; width: 18px; height: 18px; border-radius: 50%; }
    .icon.GOAL, .icon.PENALTY_GOAL { background: var(--ink); box-shadow: inset 0 0 0 4px #fff, 0 0 0 2px var(--ink); }
    .icon.OWN_GOAL { background: var(--loss-fg); box-shadow: inset 0 0 0 4px #fff, 0 0 0 2px var(--loss-fg); }
    .icon.YELLOW_CARD, .icon.RED_CARD { width: 13px; height: 18px; border-radius: 2px; background: #f2c200; }
    .icon.RED_CARD { background: #d3261b; }
    .icon.PENALTY_SAVED { border-radius: 6px; background: var(--win-fg); box-shadow: inset 0 0 0 3px #fff, 0 0 0 2px var(--win-fg); }
    .icon.SUBSTITUTION { border-radius: 4px; background: linear-gradient(135deg, var(--win-fg) 50%, var(--loss-fg) 50%); }

    .lineup { list-style: none; padding: 0; margin: 0; }
    .lineup li { display: flex; align-items: center; gap: 12px; padding: 8px 0; border-bottom: 1px solid var(--line); }
    .lineup li:last-child { border-bottom: 0; }
    .num { width: 30px; height: 30px; border-radius: 50%; background: var(--brand); color: #fff; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; font-size: 13px; flex-shrink: 0; }
    .name { flex: 1; font-weight: 600; }
  `,
})
export class MatchDetail {
  private readonly location = inject(Location);

  /** Πίσω εκεί που ήταν (π.χ. καρτέλα «Όμιλος» ή σελίδα παίκτη)· αν άνοιξε απευθείας από link, στους αγώνες. */
  protected back(event: Event): void {
    if ((history.state?.navigationId ?? 1) > 1) {
      event.preventDefault();
      this.location.back();
    }
  }

  /** Από το URL /matches/:id */
  readonly id = input.required<string>();

  protected readonly details = httpResource<MatchDetails>(() => URLS.match(this.id()));

  protected readonly ourName = computed(() => {
    const m = this.details.value()?.match;
    if (!m) return '';
    return m.homeTeam.ourTeam ? m.homeTeam.name : m.awayTeam.name;
  });

  protected readonly outcomeLabel = OUTCOME_LABEL;
  protected readonly matchDay = matchDay;
  protected readonly time = time;
}
