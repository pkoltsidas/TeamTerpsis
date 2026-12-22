import { httpResource } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { RewardsApi, URLS } from '../core/api.service';
import { RewardsStatus } from '../core/rewards-status.service';
import { errorMessage, shortDate } from '../core/format';
import { MyRewards, Player, RedemptionStatus, RewardItem } from '../core/models';

const STATUS: Record<RedemptionStatus, { label: string; cls: string }> = {
  PENDING: { label: 'ΣΕ ΑΝΑΜΟΝΗ', cls: 'badge badge-DRAW' },
  COMPLETED: { label: 'ΠΑΡΑΔΟΘΗΚΕ', cls: 'badge badge-WIN' },
  REJECTED: { label: 'ΑΠΟΡΡΙΦΘΗΚΕ', cls: 'badge badge-LOSS' },
  CANCELLED: { label: 'ΑΚΥΡΩΘΗΚΕ', cls: 'badge badge-muted' },
};

/**
 * Η καρτέλα «Επιβραβεύσεις» των ρυθμίσεων λογαριασμού: πορτοφόλι πόντων, πώς κερδίζονται,
 * αγαπημένος παίκτης, κατάλογος δώρων, αιτήματα εξαργύρωσης και ιστορικό.
 * Οι πόντοι αφαιρούνται όταν ο σύλλογος παραδώσει το δώρο· μέχρι τότε είναι «δεσμευμένοι».
 */
@Component({
  selector: 'app-rewards-panel',
  imports: [FormsModule],
  template: `
    @if (data.error()) {
      <p class="error-box" role="alert">Δεν φορτώθηκαν οι επιβραβεύσεις σου. Δοκίμασε ξανά.</p>
    } @else if (!data.hasValue()) {
      <div class="skeleton"></div>
    } @else {
      @let r = data.value();
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }

      <!-- Πορτοφόλι -->
      <section class="card wallet" aria-labelledby="h-wallet">
        <span id="h-wallet" class="wallet-label">Οι πόντοι μου</span>
        <strong class="wallet-total">{{ r.available }}</strong>
        <span class="wallet-sub">διαθέσιμοι πόντοι</span>
        @if (r.reserved > 0) {
          <span class="wallet-note">+ {{ r.reserved }} δεσμευμένοι σε αιτήματα που περιμένουν τον σύλλογο</span>
        }
      </section>

      <!-- Πώς κερδίζω -->
      <section class="card block" aria-labelledby="h-earn">
        <div class="block-head">
          <h2 id="h-earn">Πώς κερδίζεις πόντους</h2>
        </div>
        <ul class="earn">
          <li><strong>+{{ r.rules.pointsPerGoal }}</strong><span>για κάθε γκολ του αγαπημένου σου παίκτη</span></li>
          <li><strong>+{{ r.rules.pointsPerAssist }}</strong><span>για κάθε ασίστ του αγαπημένου σου παίκτη</span></li>
          <li><strong>+{{ r.rules.pointsPerCleanSheet }}</strong><span>αν ο αγαπημένος σου είναι τερματοφύλακας, έπαιξε και η ομάδα δεν δέχτηκε γκολ</span></li>
          <li><strong>+{{ r.rules.pointsPerPenaltySave }}</strong><span>για κάθε πέναλτι που αποκρούει ο αγαπημένος σου τερματοφύλακας</span></li>
          <li><strong>+{{ r.rules.pointsPerOnTimeMonth }}</strong><span>για κάθε μήνα συνδρομής που πληρώνεις πριν λήξει</span></li>
        </ul>
      </section>

      <!-- Αγαπημένος παίκτης -->
      <section class="card block" aria-labelledby="h-fav">
        <div class="block-head">
          <h2 id="h-fav">Αγαπημένος παίκτης</h2>
          <p class="muted small">Μετράει από τον επόμενο αγώνα: αν αλλάξεις παίκτη, ισχύει από την επόμενη σέντρα.</p>
        </div>
        @if (r.favorite; as f) {
          <div class="fav">
            <span class="shirt" aria-hidden="true">{{ f.shirtNumber ?? '–' }}</span>
            <div class="fav-info">
              <strong>{{ f.fullName }}</strong>
              <span class="muted small">{{ f.positionLabel }} · από {{ shortDate(f.since) }}</span>
              @if (!f.active) { <span class="small warn">Δεν είναι πια στο ρόστερ: διάλεξε άλλον παίκτη.</span> }
            </div>
          </div>
        } @else {
          <p class="notice small">Δεν έχεις διαλέξει ακόμα. Διάλεξε τον παίκτη σου για να μαζεύεις πόντους με τα γκολ και τις ασίστ του.</p>
        }
        <div class="pick">
          <div class="field">
            <label for="fav">{{ r.favorite ? 'Αλλαγή παίκτη' : 'Διάλεξε παίκτη' }}</label>
            <select id="fav" class="input" [(ngModel)]="chosen" [disabled]="busy()">
              <option [ngValue]="null">— Κανένας —</option>
              @for (p of roster(); track p.id) {
                <option [ngValue]="p.id">{{ p.shirtNumber != null ? p.shirtNumber + '. ' : '' }}{{ p.fullName }} · {{ p.positionLabel }}</option>
              }
            </select>
          </div>
          <button class="btn btn-primary" type="button" (click)="saveFavorite()" [disabled]="busy() || chosen() === (r.favorite?.playerId ?? null)">
            Αποθήκευση
          </button>
        </div>
      </section>

      <!-- Δώρα -->
      <section class="card block" aria-labelledby="h-shop">
        <div class="block-head">
          <h2 id="h-shop">Εξαργύρωση πόντων</h2>
          <p class="muted small">Κάνε αίτημα και ο σύλλογος θα επικοινωνήσει μαζί σου για την παράδοση. Οι πόντοι αφαιρούνται όταν παραλάβεις το δώρο.</p>
        </div>
        <ul class="shop">
          @for (item of r.catalog; track item.id) {
            <li>
              <div class="item-info">
                <strong>{{ item.name }}</strong>
                @if (item.description) { <span class="muted small">{{ item.description }}</span> }
                <div class="progress" role="progressbar" [attr.aria-valuenow]="progress(item, r.available)" aria-valuemin="0" aria-valuemax="100"
                     [attr.aria-label]="'Πρόοδος για ' + item.name">
                  <span [style.width.%]="progress(item, r.available)"></span>
                </div>
                <span class="small">
                  @if (r.available >= item.costPoints) { <span class="ok">Το έχεις!</span> }
                  @else { <span class="muted">Σου λείπουν {{ item.costPoints - r.available }} πόντοι</span> }
                </span>
              </div>
              <div class="item-side">
                <span class="cost">{{ item.costPoints }} <small>πόντοι</small></span>
                <button class="btn btn-primary btn-small" type="button" (click)="redeem(item)" [disabled]="busy() || r.available < item.costPoints">
                  Εξαργύρωση
                </button>
              </div>
            </li>
          } @empty {
            <li class="muted small">Δεν υπάρχουν δώρα αυτή τη στιγμή.</li>
          }
        </ul>
      </section>

      <!-- Αιτήματα -->
      @if (r.redemptions.length) {
        <section class="card block" aria-labelledby="h-req">
          <div class="block-head">
            <h2 id="h-req">Τα αιτήματά μου</h2>
          </div>
          <ul class="rows">
            @for (q of r.redemptions; track q.id) {
              <li>
                <div class="row-info">
                  <strong>{{ q.rewardName }}</strong>
                  <span class="muted small">{{ shortDate(q.requestedAt) }} · {{ q.costPoints }} πόντοι</span>
                  @if (q.adminNote) { <span class="small">Σύλλογος: {{ q.adminNote }}</span> }
                </div>
                <div class="row-side">
                  <span [class]="status[q.status].cls">{{ status[q.status].label }}</span>
                  @if (q.status === 'PENDING') {
                    <button class="btn btn-ghost btn-small" type="button" (click)="cancel(q.id, q.rewardName)" [disabled]="busy()">Ακύρωση</button>
                  }
                </div>
              </li>
            }
          </ul>
        </section>
      }

      <!-- Ιστορικό -->
      <section class="card block" aria-labelledby="h-hist">
        <div class="block-head">
          <h2 id="h-hist">Ιστορικό πόντων</h2>
        </div>
        <ul class="rows">
          @for (e of r.history; track e.id) {
            <li>
              <div class="row-info">
                <strong>{{ e.reasonLabel }}</strong>
                <span class="muted small">{{ shortDate(e.createdAt) }} · {{ e.description }}</span>
              </div>
              <span class="pts" [class.minus]="e.points < 0">{{ e.points > 0 ? '+' : '' }}{{ e.points }}</span>
            </li>
          } @empty {
            <li class="muted small">Δεν έχεις κερδίσει πόντους ακόμα.</li>
          }
        </ul>
      </section>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 16px; }
    .block { display: flex; flex-direction: column; gap: 16px; padding: 22px 24px; }
    .block-head { display: flex; flex-direction: column; gap: 4px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
    h2 { font-size: 18px; font-weight: 800; }
    .notice { background: var(--accent-soft); border-radius: 12px; padding: 14px; margin: 0; }
    .ok { color: var(--win-fg); font-weight: 700; }
    .warn { color: var(--loss-fg); font-weight: 600; }

    .wallet {
      display: flex; flex-direction: column; align-items: flex-start; gap: 2px; padding: 22px 24px;
      background: linear-gradient(135deg, var(--brand-2) -20%, var(--brand) 45%, var(--brand-dark) 100%); color: #fff;
    }
    .wallet-label { font-size: 13px; font-weight: 700; letter-spacing: 0.06em; text-transform: uppercase; color: var(--accent); }
    .wallet-total { font-size: 44px; font-weight: 900; line-height: 1.1; }
    .wallet-sub { font-size: 14px; opacity: 0.9; }
    .wallet-note { margin-top: 8px; font-size: 13px; color: var(--accent); }

    .earn { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
    .earn li { display: flex; flex-direction: column; gap: 4px; background: var(--bg); border-radius: 12px; padding: 14px; }
    .earn strong { font-size: 22px; font-weight: 900; color: var(--brand); }
    .earn span { font-size: 13px; color: var(--ink-2); }

    .fav { display: flex; align-items: center; gap: 14px; }
    .shirt {
      width: 52px; height: 52px; border-radius: 12px; flex-shrink: 0;
      display: flex; align-items: center; justify-content: center;
      background: var(--brand); color: #fff; font-size: 20px; font-weight: 900;
    }
    .fav-info { display: flex; flex-direction: column; gap: 2px; }
    .fav-info strong { font-size: 16px; }
    .pick { display: flex; align-items: flex-end; gap: 10px; }
    .pick .field { flex: 1; }

    .shop, .rows { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; }
    .shop li, .rows li { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 12px 0; border-bottom: 1px solid var(--line); }
    .shop li:last-child, .rows li:last-child { border-bottom: 0; }
    .item-info, .row-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 4px; }
    .item-side { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; flex-shrink: 0; }
    .row-side { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
    .cost { font-size: 18px; font-weight: 900; color: var(--brand); }
    .cost small { font-size: 12px; font-weight: 600; color: var(--muted); }
    .progress { height: 6px; border-radius: 3px; background: var(--line); overflow: hidden; max-width: 260px; }
    .progress span { display: block; height: 100%; background: var(--win-fg); border-radius: 3px; }
    .pts { font-size: 16px; font-weight: 900; color: var(--win-fg); flex-shrink: 0; }
    .pts.minus { color: var(--loss-fg); }

    @media (max-width: 767px) {
      .block { padding: 18px 16px; }
      .earn { grid-template-columns: 1fr; }
      .pick { flex-direction: column; align-items: stretch; }
      .shop li { flex-direction: column; align-items: stretch; }
      .item-side { flex-direction: row; justify-content: space-between; align-items: center; }
    }
  `,
})
export class RewardsPanel {
  private readonly api = inject(RewardsApi);
  private readonly rewardsStatus = inject(RewardsStatus);

  protected readonly data = httpResource<MyRewards>(() => URLS.myRewards);
  private readonly players = httpResource<Player[]>(() => URLS.players);

  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  /** Ο παίκτης που έχει επιλέξει στη λίστα (πριν πατήσει «Αποθήκευση»). */
  protected readonly chosen = signal<string | null>(null);

  protected readonly status = STATUS;
  protected readonly shortDate = shortDate;

  protected readonly roster = computed(() =>
    (this.players.hasValue() ? this.players.value() : []).slice().sort(
      (a, b) => (a.shirtNumber ?? 999) - (b.shirtNumber ?? 999) || a.fullName.localeCompare(b.fullName, 'el'),
    ),
  );

  constructor() {
    // Ο χρήστης βλέπει τα δώρα: η ειδοποίηση «Ένα δώρο περιμένει» δεν χρειάζεται όσο είναι εδώ (και μετά, για τα ίδια δώρα).
    this.rewardsStatus.viewingRewards.set(true);
    inject(DestroyRef).onDestroy(() => this.rewardsStatus.viewingRewards.set(false));

    // Η λίστα δείχνει τον τρέχοντα αγαπημένο μόλις φορτωθεί (και μετά από κάθε αλλαγή).
    effect(() => {
      if (this.data.hasValue()) this.chosen.set(this.data.value().favorite?.playerId ?? null);
    });
  }

  protected progress(item: RewardItem, available: number): number {
    return Math.max(0, Math.min(100, Math.round((available / item.costPoints) * 100)));
  }

  protected saveFavorite(): void {
    const id = this.chosen();
    const name = this.roster().find((p) => p.id === id)?.fullName;
    this.run(this.api.setFavorite(id), name ? `Ο ${name} είναι πλέον ο αγαπημένος σου παίκτης.` : 'Δεν έχεις πλέον αγαπημένο παίκτη.');
  }

  protected redeem(item: RewardItem): void {
    if (!confirm(`Αίτημα για «${item.name}» με ${item.costPoints} πόντους;\nΟι πόντοι αφαιρούνται όταν παραλάβεις το δώρο.`)) return;
    this.run(this.api.redeem(item.id), `Το αίτημα για «${item.name}» στάλθηκε στον σύλλογο.`);
  }

  protected cancel(id: string, name: string): void {
    if (!confirm(`Ακύρωση του αιτήματος για «${name}»;`)) return;
    this.run(this.api.cancel(id), 'Το αίτημα ακυρώθηκε και οι πόντοι αποδεσμεύτηκαν.');
  }

  private run(call: Observable<MyRewards>, success: string): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: (r) => {
        this.busy.set(false);
        this.data.set(r);
        this.done.set(success);
        // Οι πόντοι στο μενού (και η ειδοποίηση) να ακολουθούν την εξαργύρωση / ακύρωση
        this.rewardsStatus.refresh();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
