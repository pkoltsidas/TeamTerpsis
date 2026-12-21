import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { TEAM_SHORT_NAME } from '../core/config';
import { OUTCOME_LABEL, matchDay, shortDate, time } from '../core/format';
import { Match, Team } from '../core/models';

type Scope = 'team' | 'league';
type View = 'upcoming' | 'results';

/**
 * Αγώνες σε δύο καρτέλες:
 *  - «Τερψιθέα»: μόνο οι δικοί μας (πρόγραμμα και αποτελέσματα)
 *  - «Όμιλος»: όλες οι ομάδες, ομαδοποιημένα ανά αγωνιστική
 * Η επιλογή μένει στο URL (?scope=league&view=results), ώστε το «πίσω» από έναν αγώνα να γυρνάει στην ίδια καρτέλα.
 */
@Component({
  selector: 'app-matches',
  imports: [RouterLink],
  template: `
    <header class="page-header">
      <h1>Αγώνες</h1>
      <div class="segmented scope" role="tablist" aria-label="Ποιοι αγώνες">
        <button type="button" role="tab" [class.active]="currentScope() === 'team'" [attr.aria-selected]="currentScope() === 'team'"
                (click)="go('team', currentView())">{{ teamName }}</button>
        <button type="button" role="tab" [class.active]="currentScope() === 'league'" [attr.aria-selected]="currentScope() === 'league'"
                (click)="go('league', currentView())">Όμιλος</button>
      </div>
    </header>

    <main class="page-body">
      <div class="segmented sub" role="tablist" aria-label="Πρόγραμμα ή αποτελέσματα">
        <button type="button" role="tab" [class.active]="currentView() === 'upcoming'" [attr.aria-selected]="currentView() === 'upcoming'"
                (click)="go(currentScope(), 'upcoming')">Πρόγραμμα</button>
        <button type="button" role="tab" [class.active]="currentView() === 'results'" [attr.aria-selected]="currentView() === 'results'"
                (click)="go(currentScope(), 'results')">Αποτελέσματα</button>
      </div>

      @if (matches.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκαν οι αγώνες. <button class="link" type="button" (click)="matches.reload()">Δοκίμασε ξανά</button></p>
      } @else if (matches.isLoading() && !matches.hasValue()) {
        <div class="skeleton"></div><div class="skeleton"></div><div class="skeleton"></div>
      } @else {
        @for (g of groups(); track g.key) {
          @if (g.title) { <h2 class="eyebrow round">{{ g.title }}</h2> }
          @for (m of g.matches; track m.id) {
            <a class="card card-link match" [class.ours-match]="currentScope() === 'league' && isOurs(m)" [routerLink]="['/matches', m.id]">
              <div class="meta muted small">
                @if (m.status === 'FINISHED') {
                  <span>{{ shortDate(m.kickoff) }}@if (currentScope() === 'team' && m.round) { · {{ m.round }}η }</span>
                  @if (m.outcome) { <span class="badge" [class]="'badge-' + m.outcome">{{ outcomeLabel[m.outcome] }}</span> }
                } @else {
                  <span>{{ matchDay(m.kickoff) }}</span>
                  @if (m.status === 'POSTPONED') {
                    <span class="badge badge-LOSS">Αναβλήθηκε</span>
                  } @else if (currentScope() === 'team' && m.round) {
                    <span>{{ m.round }}η αγωνιστική</span>
                  }
                }
              </div>
              <div class="teams">
                <span class="team" [class.ours]="m.homeTeam.ourTeam">{{ m.homeTeam.name }}</span>
                @if (m.status === 'FINISHED') {
                  <span class="score">{{ m.homeScore }} – {{ m.awayScore }}</span>
                } @else {
                  <span class="time">{{ time(m.kickoff) }}</span>
                }
                <span class="team right" [class.ours]="m.awayTeam.ourTeam">{{ m.awayTeam.name }}</span>
              </div>
              @if (m.status !== 'FINISHED' && m.venue) {
                <span class="muted small">{{ m.venue }}</span>
              }
            </a>
          }
          @if (g.bye) {
            <div class="card bye muted small">
              <span><strong class="team">{{ g.bye.name }}</strong></span>
              <span class="badge">ΡΕΠΟ</span>
            </div>
          }
        } @empty {
          <p class="empty">{{ emptyText() }}</p>
        }
      }
    </main>
  `,
  styles: `
    .scope { margin-top: 12px; }
    .sub { align-self: flex-start; }
    .round { margin-top: 8px; }
    .bye { display: flex; align-items: center; justify-content: space-between; gap: 8px; border-style: dashed; }
    .match { display: flex; flex-direction: column; gap: 10px; }
    .ours-match { box-shadow: inset 4px 0 0 var(--brand); }
    .meta { display: flex; justify-content: space-between; align-items: center; font-weight: 600; }
    .teams { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
    .team { flex: 1; font-size: 15px; font-weight: 600; }
    .team.ours { font-weight: 800; }
    .right { text-align: right; }
    .time { background: var(--bg); border-radius: 8px; padding: 6px 10px; font-weight: 800; }
    .score { background: var(--brand); color: #fff; border-radius: 8px; padding: 6px 12px; font-size: 17px; font-weight: 800; white-space: nowrap; }
    .link { background: none; border: 0; padding: 0; text-decoration: underline; font-weight: 700; color: inherit; cursor: pointer; }
  `,
})
export class Matches {
  private readonly router = inject(Router);

  /** Από το URL: ?scope=team|league&view=upcoming|results */
  readonly scope = input<string>();
  readonly view = input<string>();

  protected readonly currentScope = computed<Scope>(() => (this.scope() === 'league' ? 'league' : 'team'));
  protected readonly currentView = computed<View>(() => (this.view() === 'results' ? 'results' : 'upcoming'));

  protected readonly matches = httpResource<Match[]>(() => {
    const view = this.currentView();
    return URLS.matches(this.currentScope() === 'league' ? (`league-${view}` as const) : view);
  });

  /** Όλες οι ομάδες (μόνο στον όμιλο): για το ρεπό. */
  protected readonly teams = httpResource<Team[]>(() => (this.currentScope() === 'league' ? URLS.teams : undefined));

  /** Στον όμιλο: ανά αγωνιστική. Στη δική μας καρτέλα: μία λίστα. */
  protected readonly groups = computed(() => {
    const list = this.matches.value() ?? [];
    if (this.currentScope() === 'team') return list.length ? [{ key: 'all', title: '', matches: list }] : [];
    const groups: { key: string; title: string; matches: Match[]; bye?: Team }[] = [];
    for (const m of list) {
      const key = m.round ? `r${m.round}` : 'none';
      let g = groups.find((x) => x.key === key);
      if (!g) {
        g = { key, title: m.round ? `${m.round}η αγωνιστική` : 'Χωρίς αγωνιστική', matches: [] };
        groups.push(g);
      }
      g.matches.push(m);
    }
    // Μονός αριθμός ομάδων: σε γεμάτη αγωνιστική, η ομάδα που περισσεύει έχει ρεπό.
    const teams = this.teams.value() ?? [];
    if (teams.length % 2 === 1) {
      for (const g of groups) {
        if (g.key === 'none' || g.matches.length < Math.floor(teams.length / 2)) continue;
        g.bye = teams.find((t) => !g.matches.some((m) => m.homeTeam.id === t.id || m.awayTeam.id === t.id));
      }
    }
    return groups;
  });

  protected readonly emptyText = computed(() => {
    const upcoming = this.currentView() === 'upcoming';
    if (this.currentScope() === 'team') return upcoming ? 'Δεν υπάρχουν προγραμματισμένοι αγώνες.' : 'Δεν υπάρχουν αποτελέσματα ακόμα.';
    return upcoming ? 'Δεν υπάρχουν προγραμματισμένοι αγώνες στον όμιλο.' : 'Δεν υπάρχουν αποτελέσματα στον όμιλο ακόμα.';
  });

  protected readonly teamName = TEAM_SHORT_NAME;
  protected readonly outcomeLabel = OUTCOME_LABEL;
  protected readonly matchDay = matchDay;
  protected readonly shortDate = shortDate;
  protected readonly time = time;

  protected isOurs(m: Match): boolean {
    return m.homeTeam.ourTeam || m.awayTeam.ourTeam;
  }

  protected go(scope: Scope, view: View): void {
    this.router.navigate([], { queryParams: { scope, view }, replaceUrl: true });
  }
}
