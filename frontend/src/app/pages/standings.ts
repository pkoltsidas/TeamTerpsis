import { httpResource } from '@angular/common/http';
import { Component } from '@angular/core';
import { URLS } from '../core/api.service';
import { StandingRow } from '../core/models';

@Component({
  selector: 'app-standings',
  template: `
    <header class="page-header">
      <h1>Βαθμολογία</h1>
      @if (table.hasValue() && table.value().length) {
        <p class="sub">Μετά από {{ maxPlayed() }} αγωνιστικές</p>
      }
    </header>
    <main class="page-body">
      @if (table.error()) {
        <p class="error-box" role="alert">Δεν φορτώθηκε η βαθμολογία.</p>
      } @else if (!table.hasValue()) {
        <div class="skeleton" style="min-height: 400px"></div>
      } @else if (table.value().length === 0) {
        <p class="empty">Δεν έχουν καταχωριστεί ομάδες ακόμα.</p>
      } @else {
        <div class="card wrap">
          <table>
            <thead>
              <tr>
                <th scope="col" class="c">#</th>
                <th scope="col" class="l">Ομάδα</th>
                <th scope="col" class="c"><abbr title="Αγώνες">Αγ</abbr></th>
                <th scope="col" class="c"><abbr title="Νίκες">Ν</abbr></th>
                <th scope="col" class="c"><abbr title="Ισοπαλίες">Ι</abbr></th>
                <th scope="col" class="c"><abbr title="Ήττες">Η</abbr></th>
                <th scope="col" class="c opt"><abbr title="Γκολ υπέρ">ΓΥ</abbr></th>
                <th scope="col" class="c opt"><abbr title="Γκολ κατά">ΓΚ</abbr></th>
                <th scope="col" class="c"><abbr title="Διαφορά τερμάτων">ΓΔ</abbr></th>
                <th scope="col" class="c strong"><abbr title="Βαθμοί">Β</abbr></th>
              </tr>
            </thead>
            <tbody>
              @for (r of table.value(); track r.teamId) {
                <tr [class.ours]="r.ourTeam">
                  <td class="c pos">{{ r.position }}</td>
                  <th scope="row" class="l team">{{ r.teamName }}</th>
                  <td class="c">{{ r.played }}</td>
                  <td class="c">{{ r.wins }}</td>
                  <td class="c">{{ r.draws }}</td>
                  <td class="c">{{ r.losses }}</td>
                  <td class="c opt">{{ r.goalsFor }}</td>
                  <td class="c opt">{{ r.goalsAgainst }}</td>
                  <td class="c">{{ r.goalDifference > 0 ? '+' : '' }}{{ r.goalDifference }}</td>
                  <td class="c strong">{{ r.points }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <p class="muted small legend">
          Αγ: αγώνες · Ν: νίκες · Ι: ισοπαλίες · Η: ήττες · ΓΥ: γκολ υπέρ · ΓΚ: γκολ κατά · ΓΔ: διαφορά τερμάτων · Β: βαθμοί.
          Η βαθμολογία ενημερώνεται αυτόματα με κάθε αποτέλεσμα.
        </p>
      }
    </main>
  `,
  styles: `
    .wrap { padding: 4px 6px; overflow-x: auto; }
    table { width: 100%; border-collapse: separate; border-spacing: 0; font-size: 14px; }
    th, td { padding: 11px 4px; border-bottom: 1px solid #e1e7f1; }
    thead th { font-size: 12px; color: var(--muted); font-weight: 700; border-bottom-color: #cfd9e9; }
    tbody tr:last-child > * { border-bottom: 0; }
    abbr { text-decoration: none; }
    .c { text-align: center; }
    .l { text-align: left; }
    .team { font-weight: 600; }
    .pos { color: var(--muted); font-weight: 700; }
    .strong { font-weight: 800; color: var(--ink); }
    tr.ours > * { background: var(--accent-soft); }
    tr.ours .team { font-weight: 800; }
    tr.ours > :first-child { border-radius: 8px 0 0 8px; }
    tr.ours > :last-child { border-radius: 0 8px 8px 0; }
    .legend { line-height: 1.5; }
    /* Στο πολύ στενό κινητό κρύβονται τα γκολ υπέρ/κατά, ώστε οι βαθμοί να φαίνονται πάντα. */
    @media (max-width: 399px) { .opt { display: none; } }
  `,
})
export class Standings {
  protected readonly table = httpResource<StandingRow[]>(() => URLS.standings);

  protected maxPlayed(): number {
    return Math.max(0, ...(this.table.value() ?? []).map((r) => r.played));
  }
}
