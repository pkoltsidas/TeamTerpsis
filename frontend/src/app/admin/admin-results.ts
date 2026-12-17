import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, shortDate, time } from '../core/format';
import { Match, Round } from '../core/models';
import { AdminMatchDetails } from './admin-match-details';

/** Το σκορ που πληκτρολογεί ο admin σε έναν αγώνα, πριν το αποθηκεύσει. */
interface Draft { home: number | null; away: number | null; }
/** Μήνυμα αποτελέσματος για έναν αγώνα (επιτυχία ή σφάλμα). */
interface Note { ok: boolean; text: string; }

/**
 * Αποτελέσματα ανά αγωνιστική: διαλέγεις αγωνιστική, βλέπεις όλους τους αγώνες της
 * και περνάς ή διορθώνεις το σκορ του καθενός στη θέση του. Στους αγώνες της ομάδας μας
 * ανοίγουν από κάτω τα γκολ, οι κάρτες, οι αλλαγές και η σύνθεση.
 */
@Component({
  selector: 'app-admin-results',
  imports: [AdminMatchDetails],
  template: `
    @if (rounds.value(); as list) {
      @if (list.length === 0) {
        <p class="empty">Δεν υπάρχουν αγώνες. Πρόσθεσε αγώνες στην καρτέλα «Προσθήκη αγώνα».</p>
      } @else {
        <nav class="rounds" aria-label="Αγωνιστικές">
          @for (r of list; track r.round) {
            <button type="button" class="round-chip" [class.active]="r.round === current()?.round"
                    [class.complete]="r.finished === r.total" [attr.aria-current]="r.round === current()?.round ? 'true' : null"
                    (click)="goTo(r.round)">
              <span class="r-no">{{ r.round }}η</span>
              <span class="r-count">{{ r.finished === r.total ? '✓' : r.finished + '/' + r.total }}</span>
            </button>
          }
        </nav>

        @if (current(); as r) {
          <div class="round-head">
            <button class="btn btn-small btn-ghost" type="button" (click)="step(-1)" [disabled]="!hasPrev()" aria-label="Προηγούμενη αγωνιστική">‹</button>
            <div class="round-title">
              <h2>{{ r.round }}η αγωνιστική</h2>
              <span class="muted small">{{ r.finished }} από {{ r.total }} αγώνες με αποτέλεσμα</span>
            </div>
            <button class="btn btn-small btn-ghost" type="button" (click)="step(1)" [disabled]="!hasNext()" aria-label="Επόμενη αγωνιστική">›</button>
          </div>

          @for (m of r.matches; track m.id) {
            @let d = draft(m);
            @let note = notes()[m.id];
            @let locked = m.status === 'FINISHED' && !isFixing(m);
            <article class="card match" [class.ours]="isOurs(m)" [class.done]="m.status === 'FINISHED'">
              <div class="meta muted small">
                <span>{{ shortDate(m.kickoff) }} · {{ time(m.kickoff) }}@if (m.venue) { · {{ m.venue }} }</span>
                @switch (m.status) {
                  @case ('FINISHED') { <span class="badge ok">Τελικό</span> }
                  @case ('POSTPONED') { <span class="badge warn">Αναβλήθηκε</span> }
                  @default { <span class="badge">Χωρίς σκορ</span> }
                }
              </div>

              <form class="score-row" (submit)="$event.preventDefault(); save(m)">
                <label class="team home" [for]="'h-' + m.id">{{ m.homeTeam.name }}</label>
                <input class="input score" [id]="'h-' + m.id" type="number" min="0" inputmode="numeric"
                       [value]="d.home ?? ''" (input)="setDraft(m, 'home', $event)" [readOnly]="locked" [class.locked]="locked"
                       [attr.aria-label]="'Γκολ ' + m.homeTeam.name" />
                <span class="dash" aria-hidden="true">–</span>
                <input class="input score" [id]="'a-' + m.id" type="number" min="0" inputmode="numeric"
                       [value]="d.away ?? ''" (input)="setDraft(m, 'away', $event)" [readOnly]="locked" [class.locked]="locked"
                       [attr.aria-label]="'Γκολ ' + m.awayTeam.name" />
                <label class="team away" [for]="'a-' + m.id">{{ m.awayTeam.name }}</label>
              </form>

              @if (note) {
                <p [class]="note.ok ? 'success-box' : 'error-box'" [attr.role]="note.ok ? 'status' : 'alert'">{{ note.text }}</p>
              }

              <div class="actions">
                @if (locked) {
                  <button class="btn btn-small btn-primary" type="button" (click)="startFix(m)" [disabled]="busy() === m.id">Διόρθωση σκορ</button>
                } @else if (m.status === 'FINISHED') {
                  <button class="btn btn-small btn-primary" type="button" (click)="save(m)" [disabled]="!canSave(m) || busy() === m.id">Αποθήκευση διόρθωσης</button>
                  <button class="btn btn-small btn-ghost" type="button" (click)="cancelFix(m)" [disabled]="busy() === m.id">Άκυρο</button>
                } @else {
                  <button class="btn btn-small btn-primary" type="button" (click)="save(m)" [disabled]="!canSave(m) || busy() === m.id">Αποθήκευση</button>
                }
                @if (locked) {
                  <button class="btn btn-small btn-ghost" type="button" (click)="undo(m)" [disabled]="busy() === m.id">Ακύρωση αποτελέσματος</button>
                } @else if (m.status !== 'POSTPONED') {
                  <button class="btn btn-small btn-ghost" type="button" (click)="postpone(m)" [disabled]="busy() === m.id">Αναβολή</button>
                }
                @if (isOurs(m)) {
                  <button class="btn btn-small btn-ghost" type="button" (click)="toggleDetails(m)" [attr.aria-expanded]="openId() === m.id">
                    {{ openId() === m.id ? 'Κλείσιμο λεπτομερειών' : 'Γκολ, κάρτες & σύνθεση' }}
                  </button>
                }
              </div>
            </article>

            @if (openId() === m.id) {
              <section class="details" [attr.aria-label]="'Λεπτομέρειες: ' + m.homeTeam.name + ' – ' + m.awayTeam.name">
                <app-admin-match-details [matchId]="m.id" />
              </section>
            }
          }
        }
      }
    } @else if (rounds.isLoading()) {
      <div class="skeleton" style="min-height: 300px"></div>
    } @else if (rounds.error()) {
      <p class="error-box" role="alert">Δεν φορτώθηκαν οι αγωνιστικές.</p>
    }
  `,
  styleUrl: './admin-page.scss',
  styles: `
    .rounds { display: flex; gap: 6px; overflow-x: auto; padding-bottom: 4px; margin-bottom: 12px; }
    .round-chip { flex: 0 0 auto; display: flex; flex-direction: column; align-items: center; gap: 2px; min-width: 52px;
      padding: 6px 10px; border-radius: 12px; border: 1px solid var(--line); background: transparent; color: inherit; cursor: pointer; }
    .round-chip .r-no { font-weight: 800; }
    .round-chip .r-count { font-size: 12px; color: var(--muted); }
    .round-chip.complete .r-count { color: var(--win-fg); }
    .round-chip.active { background: var(--brand); color: #fff; border-color: transparent; }
    .round-chip.active .r-count { color: inherit; opacity: .8; }
    .round-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px; }
    .round-title { text-align: center; }
    .round-title h2 { margin: 0; }
    .match { display: flex; flex-direction: column; gap: 10px; margin-bottom: 10px; }
    .match.ours { border-left: 4px solid var(--brand); }
    .meta { display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap; }
    .badge { font-size: 12px; font-weight: 700; padding: 2px 8px; border-radius: 999px; background: var(--line); color: var(--ink-2); }
    .badge.ok { background: var(--win-bg); color: var(--win-fg); }
    .badge.warn { background: #fff4d6; color: #6b4b00; }
    .score-row { display: grid; grid-template-columns: 1fr 64px auto 64px 1fr; align-items: center; gap: 8px; }
    .team { font-weight: 700; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .team.home { text-align: right; }
    .score { min-height: 48px; text-align: center; font-size: 22px; font-weight: 800; padding: 0 4px; }
    /* Στο στενό κινητό τα ονόματα πάνε πάνω από τα κουτιά του σκορ, ολόκληρα. */
    @media (max-width: 479px) {
      .score-row { grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); grid-template-areas: "home . away" "hs dash as"; row-gap: 6px; }
      .team { white-space: normal; overflow: visible; text-overflow: clip; overflow-wrap: anywhere; text-align: center; }
      .team.home { grid-area: home; text-align: center; }
      .team.away { grid-area: away; }
      .score:first-of-type { grid-area: hs; }
      .score:last-of-type { grid-area: as; }
      .dash { grid-area: dash; }
    }
    .score.locked { background: var(--line); cursor: default; }
    .dash { font-size: 20px; font-weight: 800; color: var(--muted); }
    .actions { display: flex; flex-wrap: wrap; gap: 6px; }
    .details { margin: -4px 0 16px; padding-left: 12px; border-left: 4px solid var(--line); }
  `,
})
export class AdminResults {
  private readonly api = inject(AdminApi);
  private readonly router = inject(Router);

  /** Από το URL: /admin/results?round=3&match=MA... */
  readonly round = input<string>();
  readonly match = input<string>();

  private readonly detailsPanel = viewChild(AdminMatchDetails);

  protected readonly rounds = httpResource<Round[]>(() => URLS.adminRounds);

  /** Ο αγώνας που περιμένει απάντηση από τον server (ένας τη φορά). */
  protected readonly busy = signal<string | null>(null);
  protected readonly drafts = signal<Record<string, Draft>>({});
  protected readonly notes = signal<Record<string, Note>>({});
  /** Αγώνες με αποτέλεσμα που ο admin έχει ανοίξει για διόρθωση σκορ. */
  protected readonly fixing = signal<ReadonlySet<string>>(new Set());

  /** Η αγωνιστική του URL· αλλιώς η πρώτη με αγώνες χωρίς σκορ· αλλιώς η τελευταία. */
  protected readonly current = computed(() => {
    const list = this.rounds.value() ?? [];
    const wanted = Number(this.round());
    const byMatch = this.match() ? list.find((r) => r.matches.some((m) => m.id === this.match())) : undefined;
    return list.find((r) => r.round === wanted) ?? byMatch ?? list.find((r) => r.finished < r.total) ?? list.at(-1) ?? null;
  });

  private readonly index = computed(() => (this.rounds.value() ?? []).findIndex((r) => r.round === this.current()?.round));
  protected readonly hasPrev = computed(() => this.index() > 0);
  protected readonly hasNext = computed(() => this.index() >= 0 && this.index() < (this.rounds.value() ?? []).length - 1);

  /** Ανοιχτές λεπτομέρειες μόνο αν ο αγώνας είναι σε αυτή την αγωνιστική. */
  protected readonly openId = computed(() => {
    const id = this.match();
    return id && this.current()?.matches.some((m) => m.id === id) ? id : null;
  });

  protected readonly shortDate = shortDate;
  protected readonly time = time;

  protected isOurs(m: Match): boolean {
    return m.homeTeam.ourTeam || m.awayTeam.ourTeam;
  }

  protected isFixing(m: Match): boolean {
    return this.fixing().has(m.id);
  }

  /** Ξεκλειδώνει το σκορ ενός αγώνα με αποτέλεσμα για διόρθωση. */
  protected startFix(m: Match): void {
    this.fixing.update((s) => new Set(s).add(m.id));
    this.clearNote(m.id);
    queueMicrotask(() => (document.getElementById('h-' + m.id) as HTMLInputElement | null)?.select());
  }

  /** Ακυρώνει τη διόρθωση: το σκορ γυρίζει στο καταχωρισμένο. */
  protected cancelFix(m: Match): void {
    this.endFix(m.id);
    this.drafts.update(({ [m.id]: _, ...rest }) => rest);
  }

  private endFix(id: string): void {
    this.fixing.update((s) => {
      const next = new Set(s);
      next.delete(id);
      return next;
    });
  }

  protected draft(m: Match): Draft {
    return this.drafts()[m.id] ?? { home: m.homeScore, away: m.awayScore };
  }

  protected setDraft(m: Match, side: 'home' | 'away', event: Event): void {
    const raw = (event.target as HTMLInputElement).value;
    const value = raw === '' ? null : Math.max(0, Math.trunc(Number(raw)));
    this.drafts.update((all) => ({ ...all, [m.id]: { ...this.draft(m), [side]: value } }));
    this.clearNote(m.id);
  }

  /** Χρειάζονται και τα δύο σκορ· σε διόρθωση, πρέπει να διαφέρει από το καταχωρισμένο. */
  protected canSave(m: Match): boolean {
    const d = this.draft(m);
    if (d.home === null || d.away === null) return false;
    return !(m.status === 'FINISHED' && d.home === m.homeScore && d.away === m.awayScore);
  }

  protected goTo(round: number): void {
    this.navigate({ round, match: null });
  }

  protected step(delta: number): void {
    const next = (this.rounds.value() ?? [])[this.index() + delta];
    if (next) this.goTo(next.round);
  }

  protected toggleDetails(m: Match): void {
    this.navigate({ round: this.current()?.round ?? null, match: this.openId() === m.id ? null : m.id });
  }

  protected save(m: Match): void {
    if (!this.canSave(m)) return;
    const d = this.draft(m);
    const fixing = m.status === 'FINISHED';
    if (fixing && !this.isFixing(m)) return;
    this.run(m, this.api.recordResult(m.id, d.home!, d.away!),
      `${fixing ? 'Διορθώθηκε' : 'Αποθηκεύτηκε'}: ${m.homeTeam.name} ${d.home} – ${d.away} ${m.awayTeam.name}`);
  }

  protected postpone(m: Match): void {
    if (!confirm(`Αναβολή του αγώνα ${m.homeTeam.name} – ${m.awayTeam.name};`)) return;
    this.run(m, this.api.changeStatus(m.id, 'POSTPONED'), 'Ο αγώνας σημειώθηκε ως αναβληθείς.');
  }

  protected undo(m: Match): void {
    if (!confirm(`Ακύρωση του σκορ ${m.homeTeam.name} ${m.homeScore} – ${m.awayScore} ${m.awayTeam.name}; Ο αγώνας θα βγει από τη βαθμολογία.`)) return;
    this.run(m, this.api.changeStatus(m.id, 'SCHEDULED'), 'Το αποτέλεσμα ακυρώθηκε.');
  }

  private run(m: Match, call: Observable<Match>, message: string): void {
    this.busy.set(m.id);
    this.clearNote(m.id);
    call.subscribe({
      next: () => {
        this.busy.set(null);
        this.endFix(m.id);
        this.drafts.update(({ [m.id]: _, ...rest }) => rest);
        this.notes.update((all) => ({ ...all, [m.id]: { ok: true, text: message } }));
        this.rounds.reload();
        if (this.openId() === m.id) this.detailsPanel()?.reload();
      },
      error: (e) => {
        this.busy.set(null);
        this.notes.update((all) => ({ ...all, [m.id]: { ok: false, text: errorMessage(e) } }));
      },
    });
  }

  private clearNote(id: string): void {
    if (this.notes()[id]) this.notes.update(({ [id]: _, ...rest }) => rest);
  }

  private navigate(params: { round: number | null; match: string | null }): void {
    this.router.navigate([], { queryParams: params, replaceUrl: true });
  }
}
