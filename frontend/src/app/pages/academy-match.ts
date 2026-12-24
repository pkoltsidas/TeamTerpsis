import { Component, computed, input } from '@angular/core';
import { TEAM_SHORT_NAME } from '../core/config';
import { OUTCOME_LABEL, matchDay, shortDate, time } from '../core/format';
import { AcademyMatch } from '../core/models';

/**
 * Ένας αγώνας της ακαδημίας: τμήμα, «Τερψιθέα – Αντίπαλος» (ανάποδα όταν παίζουμε εκτός),
 * ώρα ή σκορ και Νίκη/Ισοπαλία/Ήττα. Μόνο κείμενο για τον αντίπαλο, χωρίς σήμα.
 */
@Component({
  selector: 'app-academy-match',
  template: `
    @let m = match();
    <div class="meta muted small">
      <span class="badge badge-accent">{{ m.groupName }}</span>
      <span>{{ m.status === 'FINISHED' ? shortDate(m.kickoff) : matchDay(m.kickoff) }}@if (m.competition) { · {{ m.competition }} }</span>
      @if (m.outcome) {
        <span class="badge end" [class]="'badge-' + m.outcome">{{ outcomeLabel[m.outcome] }}</span>
      } @else if (m.status === 'POSTPONED') {
        <span class="badge badge-LOSS end">Αναβλήθηκε</span>
      }
    </div>
    <div class="teams">
      <span class="team" [class.ours]="m.home">{{ left() }}</span>
      @if (m.status === 'FINISHED') {
        <span class="score">{{ score() }}</span>
      } @else {
        <span class="time">{{ time(m.kickoff) }}</span>
      }
      <span class="team right" [class.ours]="!m.home">{{ right() }}</span>
    </div>
    @if (m.status !== 'FINISHED' && m.venue) { <span class="muted small">{{ m.venue }}</span> }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 10px; background: var(--card); border-radius: var(--radius); padding: 14px 16px; }
    .meta { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-weight: 600; }
    .end { margin-left: auto; }
    .teams { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
    .team { flex: 1; min-width: 0; font-size: 15px; font-weight: 600; overflow-wrap: anywhere; }
    .team.ours { font-weight: 800; }
    .right { text-align: right; }
    .time { background: var(--bg); border-radius: 8px; padding: 6px 10px; font-weight: 800; }
    .score { background: var(--brand); color: #fff; border-radius: 8px; padding: 6px 12px; font-size: 17px; font-weight: 800; white-space: nowrap; }
  `,
})
export class AcademyMatchRow {
  readonly match = input.required<AcademyMatch>();

  /** Εντός: εμείς αριστερά· εκτός: ο αντίπαλος αριστερά. */
  protected readonly left = computed(() => (this.match().home ? TEAM_SHORT_NAME : this.match().opponent));
  protected readonly right = computed(() => (this.match().home ? this.match().opponent : TEAM_SHORT_NAME));
  protected readonly score = computed(() => {
    const m = this.match();
    return m.home ? `${m.ourGoals} – ${m.theirGoals}` : `${m.theirGoals} – ${m.ourGoals}`;
  });

  protected readonly outcomeLabel = OUTCOME_LABEL;
  protected readonly matchDay = matchDay;
  protected readonly shortDate = shortDate;
  protected readonly time = time;
}
