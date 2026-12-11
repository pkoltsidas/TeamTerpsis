import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { URLS } from '../core/api.service';
import { initials } from '../core/format';
import { POSITIONS, Player, PlayerStats, StaffMember } from '../core/models';

type StatKey = 'appearances' | 'minutes' | 'goals' | 'assists' | 'yellowCards' | 'redCards';

/**
 * Ρόστερ σε δύο καρτέλες: «Παίκτες» (επιτελείο + παίκτες ανά θέση) και «Στατιστικά» (πίνακας σεζόν).
 * Κάθε παίκτης ανοίγει τη σελίδα του. Η καρτέλα μένει στο URL (?tab=stats).
 */
@Component({
  selector: 'app-roster',
  imports: [RouterLink],
  template: `
    <header class="page-header">
      <h1>Ρόστερ</h1>
      @if (players.hasValue()) {
        <p class="sub">{{ players.value().length }} παίκτες</p>
      }
      <div class="segmented tabs" role="tablist" aria-label="Ρόστερ ή στατιστικά">
        <button type="button" role="tab" [class.active]="!showStats()" [attr.aria-selected]="!showStats()" (click)="setTab('players')">Παίκτες</button>
        <button type="button" role="tab" [class.active]="showStats()" [attr.aria-selected]="showStats()" (click)="setTab('stats')">Στατιστικά</button>
      </div>
    </header>

    <main class="page-body">
      @if (!showStats()) {
        <!-- ================= Παίκτες ================= -->
        @if (players.error()) {
          <p class="error-box" role="alert">Δεν φορτώθηκε το ρόστερ.</p>
        } @else if (!players.hasValue()) {
          <div class="skeleton"></div><div class="skeleton"></div>
        } @else {
          <!-- Τεχνικό επιτελείο: προπονητής, γυμναστής, ιατρός -->
          @if (staff.value()?.length) {
            <section class="group" aria-labelledby="h-staff">
              <h2 class="eyebrow" id="h-staff">Τεχνικό επιτελείο</h2>
              <div class="grid staff">
                @for (s of staff.value(); track s.id) {
                  <div class="card player">
                    @if (s.photoUrl) {
                      <img class="photo" [src]="s.photoUrl" alt="" />
                    } @else {
                      <span class="no staff-badge" aria-hidden="true">{{ initials(s.fullName) }}</span>
                    }
                    <span class="name">
                      {{ s.fullName }}
                      <span class="role">{{ s.roleLabel }}</span>
                    </span>
                  </div>
                }
              </div>
            </section>
          }

          @for (g of groups(); track g.title) {
            <section class="group">
              <h2 class="eyebrow">{{ g.title }}</h2>
              <div class="grid">
                @for (p of g.players; track p.id) {
                  <a class="card card-link player" [routerLink]="['/roster', p.id]">
                    @if (p.photoUrl) {
                      <img class="photo" [src]="p.photoUrl" alt="" />
                    } @else {
                      <span class="no" aria-hidden="true">{{ p.shirtNumber ?? '–' }}</span>
                    }
                    <span class="name">
                      {{ p.fullName }}
                      @if (p.photoUrl && p.shirtNumber) { <span class="muted small">#{{ p.shirtNumber }}</span> }
                    </span>
                    <svg class="chev" aria-hidden="true" viewBox="0 0 24 24"><path d="M9 6l6 6-6 6" /></svg>
                  </a>
                }
              </div>
            </section>
          } @empty {
            <p class="empty">Το ρόστερ είναι άδειο.</p>
          }
        }
      } @else {
        <!-- ================= Στατιστικά ================= -->
        @if (stats.error()) {
          <p class="error-box" role="alert">Δεν φορτώθηκαν τα στατιστικά.</p>
        } @else if (!stats.hasValue()) {
          <div class="skeleton" style="min-height: 320px"></div>
        } @else if (stats.value().length === 0) {
          <p class="empty">Δεν υπάρχουν παίκτες ακόμα.</p>
        } @else {
          <div class="card table-wrap">
            <table>
              <caption class="sr-only">Στατιστικά παικτών σεζόν. Πάτα μια επικεφαλίδα για ταξινόμηση.</caption>
              <thead>
                <tr>
                  <th scope="col" class="l sticky">Παίκτης</th>
                  @for (c of columns; track c.key) {
                    <th scope="col" [attr.aria-sort]="sortKey() === c.key ? 'descending' : null">
                      <button type="button" class="sort" [class.on]="sortKey() === c.key" (click)="sortKey.set(c.key)" [attr.title]="c.title">
                        @if (c.icon) { <span class="card-icon" [class]="'card-icon ' + c.icon" aria-hidden="true"></span> }
                        <abbr [attr.title]="c.title">{{ c.label }}</abbr>
                      </button>
                    </th>
                  }
                </tr>
              </thead>
              <tbody>
                @for (s of sortedStats(); track s.playerId) {
                  <tr>
                    <th scope="row" class="l sticky">
                      <a [routerLink]="['/roster', s.playerId]">
                        <span class="num">{{ s.shirtNumber ?? '–' }}</span>{{ s.fullName }}
                      </a>
                    </th>
                    <td>{{ s.appearances }}</td>
                    <td>{{ s.minutes }}'</td>
                    <td class="strong">{{ s.goals }}</td>
                    <td>{{ s.assists }}</td>
                    <td>{{ s.yellowCards }}</td>
                    <td>{{ s.redCards }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <p class="muted small legend">
            Συμμετοχές και λεπτά μετράνε κάθε αγώνα που έπαιξε ο παίκτης, είτε ως βασικός είτε μπαίνοντας ως αλλαγή.
            Βγαίνουν από τις συνθέσεις και τα γεγονότα (γκολ, κάρτες, αλλαγές) των ολοκληρωμένων αγώνων.
          </p>
        }
      }
    </main>
  `,
  styles: `
    .tabs { margin-top: 12px; }
    .group { display: flex; flex-direction: column; gap: 8px; margin-top: 4px; }
    .grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
    .player { display: flex; align-items: center; gap: 10px; padding: 10px 12px; }
    .no, .photo { width: 40px; height: 40px; flex-shrink: 0; border-radius: 10px; }
    .no { background: var(--brand); color: var(--accent); font-weight: 800; display: flex; align-items: center; justify-content: center; }
    .photo { object-fit: cover; }
    .staff-badge { background: var(--accent); color: var(--brand-dark); font-size: 14px; }
    .role { font-size: 12px; font-weight: 700; color: var(--brand); text-transform: uppercase; letter-spacing: 0.04em; }
    .name { flex: 1; font-size: 14px; font-weight: 700; line-height: 1.25; min-width: 0; display: flex; flex-direction: column; }
    .chev { width: 18px; height: 18px; flex-shrink: 0; fill: none; stroke: var(--muted); stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }

    .table-wrap { padding: 4px 0; overflow-x: auto; }
    table { width: 100%; border-collapse: separate; border-spacing: 0; font-size: 14px; }
    th, td { padding: 10px 8px; border-bottom: 1px solid var(--line); text-align: center; white-space: nowrap; }
    tbody tr:last-child > * { border-bottom: 0; }
    thead th { font-size: 12px; color: var(--muted); font-weight: 700; }
    .l { text-align: left; }
    .sticky { position: sticky; left: 0; background: var(--card); z-index: 1; }
    tbody th a { display: flex; align-items: center; gap: 8px; color: var(--ink); font-weight: 700; text-decoration: none; }
    tbody th a:hover { text-decoration: underline; }
    .num { width: 24px; height: 24px; border-radius: 6px; background: var(--brand); color: #fff; font-size: 12px; font-weight: 800; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; }
    .strong { font-weight: 800; color: var(--brand); }
    .sort { background: none; border: 0; padding: 4px 6px; border-radius: 8px; font: inherit; color: inherit; cursor: pointer; display: inline-flex; align-items: center; gap: 4px; min-height: 32px; }
    .sort.on { color: var(--ink); background: var(--accent-soft); }
    abbr { text-decoration: none; }
    .card-icon { width: 9px; height: 13px; border-radius: 2px; display: inline-block; }
    .card-icon.yellow { background: #f2c200; }
    .card-icon.red { background: #d3261b; }
    .legend { line-height: 1.5; }
  `,
})
export class Roster {
  private readonly router = inject(Router);

  /** Από το URL: ?tab=stats */
  readonly tab = input<string>();
  protected readonly showStats = computed(() => this.tab() === 'stats');

  protected readonly players = httpResource<Player[]>(() => URLS.players);
  /** Αν αποτύχει, απλώς δεν φαίνεται η ενότητα: δεν χαλάει το ρόστερ. */
  protected readonly staff = httpResource<StaffMember[]>(() => URLS.staff);
  /** Φορτώνει μόνο όταν ανοίξει η καρτέλα «Στατιστικά». */
  protected readonly stats = httpResource<PlayerStats[]>(() => (this.showStats() ? URLS.playerStats : undefined));
  protected readonly initials = initials;

  protected readonly columns: { key: StatKey; label: string; title: string; icon?: string }[] = [
    { key: 'appearances', label: 'Συμμ.', title: 'Συμμετοχές' },
    { key: 'minutes', label: 'Λεπτά', title: 'Λεπτά συμμετοχής' },
    { key: 'goals', label: 'Γκολ', title: 'Γκολ' },
    { key: 'assists', label: 'Ασίστ', title: 'Ασίστ' },
    { key: 'yellowCards', label: 'Κ', title: 'Κίτρινες κάρτες', icon: 'yellow' },
    { key: 'redCards', label: 'Κ', title: 'Κόκκινες κάρτες', icon: 'red' },
  ];
  protected readonly sortKey = signal<StatKey>('goals');

  /** Φθίνουσα ταξινόμηση στη στήλη που επιλέχθηκε· ισοβαθμίες με λεπτά και μετά όνομα. */
  protected readonly sortedStats = computed(() => {
    const key = this.sortKey();
    return [...(this.stats.value() ?? [])].sort(
      (a, b) => b[key] - a[key] || b.minutes - a.minutes || a.fullName.localeCompare(b.fullName, 'el'),
    );
  });

  /** Ομαδοποίηση ανά θέση· κρύβονται οι θέσεις χωρίς παίκτες. */
  protected readonly groups = computed(() => {
    const list = this.players.value() ?? [];
    return POSITIONS.map((pos) => ({
      title: pos.group,
      players: list.filter((p) => p.position === pos.value),
    })).filter((g) => g.players.length > 0);
  });

  protected setTab(tab: 'players' | 'stats'): void {
    this.router.navigate([], { queryParams: { tab: tab === 'stats' ? 'stats' : null }, replaceUrl: true });
  }
}
