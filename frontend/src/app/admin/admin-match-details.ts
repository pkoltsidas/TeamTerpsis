import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, map } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage } from '../core/format';
import { EVENT_TYPES, EventRequest, GOAL_TYPES, Match, MatchDetails, MatchEventType, Player } from '../core/models';

type Slot = 'starter' | 'bench' | 'none';
/** Ένας παίκτης της αποστολής: βασικός/πάγκος και νούμερο αγώνα (1–20). */
interface Pick { slot: 'starter' | 'bench'; number: number | null; }

const NUMBERS = Array.from({ length: 20 }, (_, i) => i + 1);

/** Γκολ, κάρτες, αλλαγές και σύνθεση: μόνο για τους αγώνες της ομάδας μας. */
@Component({
  selector: 'app-admin-match-details',
  imports: [ReactiveFormsModule],
  template: `
    @if (details.value(); as d) {
      @let m = d.match;
      @if (!(m.homeTeam.ourTeam || m.awayTeam.ourTeam)) {
        <p class="empty">Γεγονότα και σύνθεση καταχωρίζονται μόνο στους αγώνες της ομάδας μας.</p>
      } @else {

      <!-- ---------- Γεγονότα ---------- -->
      <form class="card form" [formGroup]="form" (ngSubmit)="addEvent(m)">
        <h2>Γκολ, κάρτες, αλλαγές</h2>
        @if (goalMismatch(); as warn) {
          <p class="warn" role="status">{{ warn }}</p>
        }
        <div class="row">
          <div class="field">
            <label for="et">Τι έγινε</label>
            <select id="et" class="input" formControlName="type">
              @for (t of eventTypes; track t.value) { <option [value]="t.value">{{ t.label }}</option> }
            </select>
          </div>
          <div class="field minute">
            <label for="em">Λεπτό</label>
            <input id="em" class="input" type="number" min="1" max="150" inputmode="numeric" formControlName="minute" />
          </div>
        </div>

        <fieldset class="field">
          <legend>{{ v().type === 'OWN_GOAL' ? 'Ποια ομάδα παίρνει το γκολ' : 'Ομάδα' }}</legend>
          <div class="segmented">
            <button type="button" [class.active]="v().side === 'home'" [attr.aria-pressed]="v().side === 'home'" (click)="setSide('home')">{{ m.homeTeam.name }}</button>
            <button type="button" [class.active]="v().side === 'away'" [attr.aria-pressed]="v().side === 'away'" (click)="setSide('away')">{{ m.awayTeam.name }}</button>
          </div>
        </fieldset>

        <div class="field">
          <label for="p1">{{ labels().first }}</label>
          @if (playerFromRoster()) {
            <select id="p1" class="input" formControlName="playerId">
              <option [ngValue]="null">{{ v().type === 'GOAL' || v().type === 'PENALTY_GOAL' ? 'Άγνωστος' : 'Διάλεξε παίκτη' }}</option>
              @for (p of pickable(); track p.id) { <option [ngValue]="p.id">{{ playerLabel(p) }}</option> }
            </select>
          } @else {
            <input id="p1" class="input" formControlName="playerName" placeholder="Όνομα παίκτη (προαιρετικό στα γκολ)" maxlength="80" />
          }
        </div>

        @if (labels().second) {
          <div class="field">
            <label for="p2">{{ labels().second }}</label>
            @if (playerFromRoster()) {
              <select id="p2" class="input" formControlName="otherPlayerId">
                <option [ngValue]="null">{{ v().type === 'SUBSTITUTION' ? 'Διάλεξε παίκτη' : 'Χωρίς ασίστ' }}</option>
                @for (p of pickable(); track p.id) { <option [ngValue]="p.id">{{ playerLabel(p) }}</option> }
              </select>
            } @else {
              <input id="p2" class="input" formControlName="otherPlayerName" maxlength="80" />
            }
          </div>
        }

        @if (goalBlocked(); as blocked) { <p class="field-error" role="alert">{{ blocked }}</p> }
        @if (where() === 'event') {
          @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
          @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
        }
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy() || !!goalBlocked()">Προσθήκη</button>
      </form>

      <h2>Γεγονότα αγώνα</h2>
      <div class="list">
        @for (e of d.events; track e.id) {
          <div class="list-row">
            <div class="info">
              <span class="name">{{ e.minute }}' · {{ e.typeLabel }} · {{ e.homeTeam ? m.homeTeam.name : m.awayTeam.name }}</span>
              <span class="muted small">
                @if (e.type === 'SUBSTITUTION') {
                  ↑ {{ e.playerName }} · ↓ {{ e.otherPlayerName }}
                } @else {
                  {{ e.playerName || 'Άγνωστος' }}@if (e.otherPlayerName) { · ασίστ: {{ e.otherPlayerName }} }
                }
              </span>
            </div>
            <div class="row-actions">
              <button class="btn btn-small btn-ghost" type="button" (click)="removeEvent(m, e.id)" [disabled]="busy()">Διαγραφή</button>
            </div>
          </div>
        } @empty {
          <p class="empty">Δεν υπάρχουν γεγονότα ακόμα.</p>
        }
      </div>

      <!-- ---------- Σύνθεση (αποστολή) ---------- -->
        <section class="card form">
          <h2>Σύνθεση · {{ counts().starters }} βασικοί, {{ counts().bench }} στον πάγκο</h2>
          <p class="muted small">Κάθε παίκτης της αποστολής παίρνει νούμερο από 1 έως 20, διαφορετικό από τους υπόλοιπους.
            Προτείνεται αυτόματα το νούμερο του ρόστερ, αν είναι ελεύθερο.</p>
          @for (p of lineupCandidates(); track p.id) {
            @let pick = picks().get(p.id);
            <div class="lineup-row" [class.picked]="pick">
              <span class="pname">{{ playerLabel(p) }}@if (!p.active) { <span class="muted small"> (ανενεργός)</span> }</span>
              <div class="controls">
                @if (pick) {
                  <label class="sr-only" [for]="'no-' + p.id">Νούμερο αγώνα: {{ p.fullName }}</label>
                  <select class="input no-select" [id]="'no-' + p.id" [class.bad]="pick.number === null || duplicates().has(pick.number)"
                          [attr.aria-invalid]="pick.number === null || duplicates().has(pick.number)"
                          (change)="setNumber(p.id, $event)">
                    <option [selected]="pick.number === null" disabled value="">Νο</option>
                    @for (n of numbers; track n) {
                      <option [value]="n" [selected]="pick.number === n">{{ n }}{{ takenBy(n, p.id) ? ' · ' + takenBy(n, p.id) : '' }}</option>
                    }
                  </select>
                }
                <div class="segmented small-seg" role="group" [attr.aria-label]="'Θέση στη σύνθεση: ' + p.fullName">
                  <button type="button" [class.active]="slot(p.id) === 'starter'" [attr.aria-pressed]="slot(p.id) === 'starter'" (click)="setSlot(p, 'starter')">Βασικός</button>
                  <button type="button" [class.active]="slot(p.id) === 'bench'" [attr.aria-pressed]="slot(p.id) === 'bench'" (click)="setSlot(p, 'bench')">Πάγκος</button>
                  <button type="button" [class.active]="slot(p.id) === 'none'" [attr.aria-pressed]="slot(p.id) === 'none'" (click)="setSlot(p, 'none')">–</button>
                </div>
              </div>
            </div>
          } @empty {
            <p class="muted">Πρόσθεσε πρώτα παίκτες στο «Ρόστερ».</p>
          }
          @if (lineupProblem(); as problem) { <p class="field-error" role="alert">{{ problem }}</p> }
          @if (where() === 'lineup') {
            @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
            @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
          }
          <button class="btn btn-primary" type="button" (click)="saveLineup(m)" [disabled]="busy() || !!lineupProblem()">Αποθήκευση σύνθεσης</button>
        </section>
      }
    } @else if (details.isLoading()) {
      <div class="skeleton" style="min-height: 300px"></div>
    }
  `,
  styleUrl: './admin-page.scss',
  styles: `
    fieldset { border: 0; padding: 0; margin: 0; }
    legend { font-size: 14px; font-weight: 600; color: var(--ink-2); margin-bottom: 6px; }
    .minute { max-width: 110px; }
    .warn { background: #fff4d6; color: #6b4b00; border-radius: 12px; padding: 10px 12px; font-size: 14px; }
    .lineup-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; padding: 4px 0; border-bottom: 1px solid var(--line); }
    .pname { font-weight: 600; min-width: 0; }
    .small-seg button { min-height: 36px; padding: 0 10px; font-size: 13px; }
    .controls { display: flex; align-items: center; gap: 8px; }
    .no-select { width: auto; min-width: 72px; min-height: 36px; padding: 0 8px; font-weight: 800; }
    .no-select.bad { border-color: var(--loss-fg); color: var(--loss-fg); }
    .field-error { color: var(--loss-fg); font-size: 14px; font-weight: 600; }
  `,
})
export class AdminMatchDetails {
  private readonly api = inject(AdminApi);

  /** Ο αγώνας (της ομάδας μας) που επιλέχθηκε στη σελίδα «Αποτελέσματα». */
  readonly matchId = input.required<string>();

  protected readonly players = httpResource<Player[]>(() => URLS.adminPlayers);

  protected readonly details = httpResource<MatchDetails>(() => (this.matchId() ? URLS.match(this.matchId()) : undefined));

  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  /** Σε ποιο κομμάτι δείχνονται τα μηνύματα της τελευταίας ενέργειας. */
  protected readonly where = signal<'event' | 'lineup'>('event');

  // ---------- Φόρμα γεγονότος ----------

  protected readonly eventTypes = EVENT_TYPES;

  protected readonly form = inject(NonNullableFormBuilder).group({
    type: ['GOAL' as MatchEventType, Validators.required],
    minute: [45, [Validators.required, Validators.min(1), Validators.max(150)]],
    side: ['home' as 'home' | 'away'],
    playerId: [null as string | null],
    playerName: [''],
    otherPlayerId: [null as string | null],
    otherPlayerName: [''],
  });

  /** Οι τρέχουσες τιμές της φόρμας ως signal, για τις ετικέτες που αλλάζουν. */
  protected readonly v = toSignal(this.form.valueChanges.pipe(map(() => this.form.getRawValue())), {
    initialValue: this.form.getRawValue(),
  });

  protected readonly labels = computed(() => {
    switch (this.v().type) {
      case 'SUBSTITUTION': return { first: 'Μπαίνει', second: 'Βγαίνει' };
      case 'YELLOW_CARD':
      case 'RED_CARD': return { first: 'Παίκτης', second: '' };
      case 'OWN_GOAL': return { first: 'Ποιος το έβαλε (παίκτης του αντιπάλου)', second: '' };
      default: return { first: 'Σκόρερ', second: 'Ασίστ (προαιρετικό)' };
    }
  });

  /** Δικός μας παίκτης → λίστα από το ρόστερ, αντίπαλος → όνομα με το χέρι. */
  protected readonly playerFromRoster = computed(() => {
    const m = this.details.value()?.match;
    if (!m) return false;
    const team = this.v().side === 'home' ? m.homeTeam : m.awayTeam;
    // Στο αυτογκόλ ο παίκτης είναι της ΑΛΛΗΣ ομάδας από αυτή που παίρνει το γκολ.
    return this.v().type === 'OWN_GOAL' ? !team.ourTeam && (m.homeTeam.ourTeam || m.awayTeam.ourTeam) : team.ourTeam;
  });

  /** Αν υπάρχει σύνθεση, μόνο οι παίκτες της· αλλιώς οι ενεργοί του ρόστερ. */
  protected readonly pickable = computed(() => {
    const d = this.details.value();
    const all = this.players.value() ?? [];
    const inLineup = new Set([...(d?.starters ?? []), ...(d?.bench ?? [])].map((p) => p.playerId));
    return inLineup.size ? all.filter((p) => inLineup.has(p.id)) : all.filter((p) => p.active);
  });

  /** Γκολ που έχουν περαστεί ανά ομάδα. */
  private readonly goalCount = computed(() => {
    const goals = (this.details.value()?.events ?? []).filter((e) => GOAL_TYPES.includes(e.type));
    const home = goals.filter((e) => e.homeTeam).length;
    return { home, away: goals.length - home };
  });

  /** Υπενθύμιση αν λείπουν ακόμα γκολ σε σχέση με το σκορ. */
  protected readonly goalMismatch = computed(() => {
    const m = this.details.value()?.match;
    if (!m || m.status !== 'FINISHED') return '';
    const { home, away } = this.goalCount();
    if (home === m.homeScore && away === m.awayScore) return '';
    return `Τα γκολ που έχουν περαστεί (${home} – ${away}) δεν ταιριάζουν ακόμα με το σκορ (${m.homeScore} – ${m.awayScore}).`;
  });

  /** Γκολ που δεν χωράει στο σκορ: δεν επιτρέπεται (το ίδιο ελέγχει και ο server). */
  protected readonly goalBlocked = computed(() => {
    const m = this.details.value()?.match;
    if (!m || !GOAL_TYPES.includes(this.v().type)) return '';
    if (m.status !== 'FINISHED') return 'Πέρασε πρώτα το τελικό σκορ του αγώνα: τα γκολ ελέγχονται με βάση αυτό.';
    const home = this.v().side === 'home';
    const team = home ? m.homeTeam : m.awayTeam;
    const score = (home ? m.homeScore : m.awayScore) ?? 0;
    const recorded = home ? this.goalCount().home : this.goalCount().away;
    if (recorded < score) return '';
    const line = `${m.homeTeam.name} ${m.homeScore} – ${m.awayScore} ${m.awayTeam.name}`;
    const already = score === 0 ? `η ομάδα ${team.name} δεν σκόραρε` : `για την ομάδα ${team.name} έχουν ήδη καταχωριστεί όλα τα γκολ της (${score})`;
    return `Το σκορ του αγώνα ήταν ${line}: ${already}. Αν το σκορ είναι λάθος, διόρθωσέ το πρώτα.`;
  });

  // ---------- Σύνθεση ----------

  protected readonly numbers = NUMBERS;

  /** Οι επιλογές του admin (θέση + νούμερο)· ξαναγεμίζει όταν φορτώνεται άλλος αγώνας. */
  protected readonly picks = linkedSignal(() => {
    const d = this.details.value();
    const map = new Map<string, Pick>();
    d?.starters.forEach((p) => map.set(p.playerId, { slot: 'starter', number: p.number }));
    d?.bench.forEach((p) => map.set(p.playerId, { slot: 'bench', number: p.number }));
    return map;
  });

  protected readonly lineupCandidates = computed(() => {
    const chosen = this.picks();
    return (this.players.value() ?? []).filter((p) => p.active || chosen.has(p.id));
  });

  protected readonly counts = computed(() => {
    const values = [...this.picks().values()];
    return { starters: values.filter((s) => s.slot === 'starter').length, bench: values.filter((s) => s.slot === 'bench').length };
  });

  /** Νούμερο → όνομα του παίκτη που το έχει, για να φαίνεται στη λίστα. */
  private readonly numberOwners = computed(() => {
    const names = new Map((this.players.value() ?? []).map((p) => [p.id, p.lastName] as const));
    const owners = new Map<number, { id: string; name: string }[]>();
    for (const [id, pick] of this.picks()) {
      if (pick.number === null) continue;
      owners.set(pick.number, [...(owners.get(pick.number) ?? []), { id, name: names.get(id) ?? '' }]);
    }
    return owners;
  });

  protected readonly duplicates = computed(
    () => new Set([...this.numberOwners()].filter(([, list]) => list.length > 1).map(([n]) => n)),
  );

  protected readonly lineupProblem = computed(() => {
    const missing = [...this.picks().values()].filter((p) => p.number === null).length;
    if (missing) return missing === 1 ? 'Ένας παίκτης δεν έχει νούμερο.' : `${missing} παίκτες δεν έχουν νούμερο.`;
    const dup = [...this.duplicates()];
    if (dup.length) return `Το νούμερο ${dup.join(', ')} το έχουν δύο παίκτες: κάθε νούμερο μία φορά.`;
    return '';
  });

  /** Ξαναφόρτωση μετά από αλλαγή σκορ στη σελίδα που το περιέχει. */
  reload(): void {
    this.error.set('');
    this.done.set('');
    this.details.reload();
  }

  protected playerLabel(p: Player): string {
    return p.shirtNumber ? `${p.shirtNumber}. ${p.fullName}` : p.fullName;
  }

  protected setSide(side: 'home' | 'away'): void {
    this.form.patchValue({ side, playerId: null, playerName: '', otherPlayerId: null, otherPlayerName: '' });
  }

  protected slot(id: string): Slot {
    return this.picks().get(id)?.slot ?? 'none';
  }

  /** Ποιος άλλος έχει ήδη αυτό το νούμερο (κενό αν είναι ελεύθερο). */
  protected takenBy(n: number, exceptId: string): string {
    return (this.numberOwners().get(n) ?? []).filter((o) => o.id !== exceptId).map((o) => o.name).join(', ');
  }

  protected setSlot(p: Player, slot: Slot): void {
    this.picks.update((map) => {
      const next = new Map(map);
      if (slot === 'none') {
        next.delete(p.id);
      } else {
        // Κρατάει το νούμερο αν είχε ήδη· αλλιώς το νούμερο ρόστερ αν είναι 1–20 και ελεύθερο, αλλιώς το πρώτο ελεύθερο.
        const used = new Set([...next].filter(([id]) => id !== p.id).map(([, v]) => v.number));
        const current = next.get(p.id)?.number ?? null;
        const own = p.shirtNumber && p.shirtNumber <= 20 && !used.has(p.shirtNumber) ? p.shirtNumber : null;
        const number = current ?? own ?? NUMBERS.find((n) => !used.has(n)) ?? null;
        next.set(p.id, { slot, number });
      }
      return next;
    });
  }

  protected setNumber(id: string, event: Event): void {
    const value = Number((event.target as HTMLSelectElement).value);
    this.picks.update((map) => {
      const pick = map.get(id);
      if (!pick) return map;
      return new Map(map).set(id, { ...pick, number: value || null });
    });
  }

  protected addEvent(m: Match): void {
    if (this.form.invalid) return;
    const f = this.form.getRawValue();
    const fromRoster = this.playerFromRoster();
    const hasSecond = !!this.labels().second;
    const body: EventRequest = {
      type: f.type,
      minute: f.minute,
      teamId: f.side === 'home' ? m.homeTeam.id : m.awayTeam.id,
      playerId: fromRoster ? f.playerId : null,
      playerName: fromRoster ? null : f.playerName.trim() || null,
      otherPlayerId: fromRoster && hasSecond ? f.otherPlayerId : null,
      otherPlayerName: !fromRoster && hasSecond ? f.otherPlayerName.trim() || null : null,
    };
    this.run(this.api.addEvent(m.id, body), `Προστέθηκε: ${f.minute}' ${EVENT_TYPES.find((t) => t.value === f.type)?.label}`, 'event', () =>
      this.form.patchValue({ playerId: null, playerName: '', otherPlayerId: null, otherPlayerName: '' }),
    );
  }

  protected removeEvent(m: Match, eventId: string): void {
    if (!confirm('Διαγραφή αυτού του γεγονότος;')) return;
    this.run(this.api.deleteEvent(m.id, eventId), 'Το γεγονός διαγράφηκε.', 'event');
  }

  protected saveLineup(m: Match): void {
    if (this.lineupProblem()) return;
    const entries = [...this.picks().entries()];
    const toSlot = ([playerId, p]: [string, Pick]) => ({ playerId, number: p.number! });
    const starters = entries.filter(([, p]) => p.slot === 'starter').map(toSlot);
    const bench = entries.filter(([, p]) => p.slot === 'bench').map(toSlot);
    this.run(this.api.saveLineup(m.id, starters, bench), 'Η σύνθεση αποθηκεύτηκε.', 'lineup');
  }

  private run(call: Observable<MatchDetails>, message: string, where: 'event' | 'lineup', after?: () => void): void {
    this.where.set(where);
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: (d) => {
        this.details.set(d);
        this.done.set(message);
        this.busy.set(false);
        after?.();
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.busy.set(false);
      },
    });
  }
}
