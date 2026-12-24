import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Observable, map } from 'rxjs';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/format';
import { Avatar } from '../shared/avatar';
import { RewardsPanel } from './rewards-panel';
import { SubscriptionPanel } from './subscription-panel';

/** Οι καρτέλες της σελίδας. */
type Tab = 'profile' | 'subscription' | 'rewards' | 'security' | 'danger';
/** Όσες ανοίγουν από το URL (η διαγραφή μόνο με κλικ). */
const URL_TABS: Tab[] = ['profile', 'subscription', 'rewards', 'security'];

/** Κάθε ενότητα έχει τα δικά της μηνύματα, ώστε να φαίνονται δίπλα στη φόρμα που τα προκάλεσε. */
type Section = 'photo' | 'profile' | 'password' | 'delete';

const STRENGTH = [
  { label: 'Πολύ αδύναμος', cls: 's0' },
  { label: 'Αδύναμος', cls: 's1' },
  { label: 'Μέτριος', cls: 's2' },
  { label: 'Καλός', cls: 's3' },
  { label: 'Δυνατός', cls: 's4' },
];

/** Ρυθμίσεις λογαριασμού: προφίλ (φωτογραφία, όνομα, email), συνδρομή, επιβραβεύσεις, ασφάλεια (κωδικός), διαγραφή. */
@Component({
  selector: 'app-account',
  imports: [ReactiveFormsModule, Avatar, SubscriptionPanel, RewardsPanel],
  template: `
    <header class="page-header">
      <h1>Ρυθμίσεις λογαριασμού</h1>
      <p class="sub">Διαχειρίσου το προφίλ και την ασφάλεια του λογαριασμού σου.</p>
    </header>

    <main class="page-body">
      <div class="layout">
        <!-- ---------- Πλαϊνό μενού ---------- -->
        <aside class="side">
          <div class="card summary">
            <div class="avatar-wrap">
              <app-avatar [name]="auth.user()?.fullName ?? ''" [url]="auth.user()?.avatarUrl ?? null" [size]="72" />
              <label class="cam" [class.disabled]="busy() === 'photo'" title="Αλλαγή φωτογραφίας">
                <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z" /><circle cx="12" cy="13.5" r="3.5" /></svg>
                <span class="sr-only">Αλλαγή φωτογραφίας</span>
                <input type="file" accept="image/*" class="sr-only" (change)="pickPhoto($event)" [disabled]="busy() === 'photo'" />
              </label>
            </div>
            <strong class="name">{{ auth.user()?.fullName }}</strong>
            <span class="muted small email">{{ auth.user()?.email }}</span>
            <span class="badge" [class]="auth.isAdmin() ? 'badge badge-accent' : 'badge badge-muted'">
              {{ auth.isAdmin() ? 'Διαχειριστής' : 'Μέλος' }}
            </span>
            @if (memberSince()) { <span class="muted small">Μέλος από {{ memberSince() }}</span> }
          </div>

          <nav class="tabs" aria-label="Ενότητες ρυθμίσεων" role="tablist">
            <button type="button" role="tab" [class.active]="tab() === 'profile'" [attr.aria-selected]="tab() === 'profile'" (click)="go('profile')">
              <svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="8" r="4" /><path d="M4 21a8 8 0 0 1 16 0" /></svg>
              Προφίλ
            </button>
            <button type="button" role="tab" [class.active]="tab() === 'subscription'" [attr.aria-selected]="tab() === 'subscription'" (click)="go('subscription')">
              <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="2" /><path d="M3 10h18M7 15h4" /></svg>
              Συνδρομή
            </button>
            <button type="button" role="tab" [class.active]="tab() === 'rewards'" [attr.aria-selected]="tab() === 'rewards'" (click)="go('rewards')">
              <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M12 3l2.7 5.5 6 .9-4.3 4.2 1 6L12 16.8 6.6 19.6l1-6L3.3 9.4l6-.9z" /></svg>
              Επιβραβεύσεις
            </button>
            <button type="button" role="tab" [class.active]="tab() === 'security'" [attr.aria-selected]="tab() === 'security'" (click)="go('security')">
              <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="4" y="11" width="16" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></svg>
              Ασφάλεια
            </button>
            @if (!auth.isAdmin()) {
              <button type="button" role="tab" class="danger" [class.active]="tab() === 'danger'" [attr.aria-selected]="tab() === 'danger'" (click)="go('danger')">
                <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14" /></svg>
                Διαγραφή λογαριασμού
              </button>
            }
          </nav>
        </aside>

        <!-- ---------- Περιεχόμενο ---------- -->
        <div class="content">
          @switch (tab()) {
            @case ('profile') {
              <!-- Φωτογραφία -->
              <section class="card block" aria-labelledby="h-photo">
                <div class="block-head">
                  <h2 id="h-photo">Φωτογραφία προφίλ</h2>
                  <p class="muted small">Κόβεται τετράγωνη στο κέντρο. Τη βλέπουν μόνο τα μέλη της ομάδας.</p>
                </div>
                <div class="photo-row">
                  <app-avatar [name]="auth.user()?.fullName ?? ''" [url]="auth.user()?.avatarUrl ?? null" [size]="96" />
                  <div class="photo-actions">
                    <label class="btn btn-primary btn-small file-btn" [class.disabled]="busy() === 'photo'">
                      {{ busy() === 'photo' ? 'Ανέβασμα…' : auth.user()?.avatarUrl ? 'Αλλαγή φωτογραφίας' : 'Προσθήκη φωτογραφίας' }}
                      <input type="file" accept="image/*" class="sr-only" (change)="pickPhoto($event)" [disabled]="busy() === 'photo'" />
                    </label>
                    @if (auth.user()?.avatarUrl) {
                      <button class="btn btn-ghost btn-small" type="button" (click)="removePhoto()" [disabled]="busy() === 'photo'">Αφαίρεση</button>
                    }
                    <span class="muted small">JPG, PNG ή WebP</span>
                  </div>
                </div>
                @if (msg().section === 'photo') { <p [class]="msg().ok ? 'success-box' : 'error-box'" role="status">{{ msg().text }}</p> }
              </section>

              <!-- Κωδικός μέλους -->
              <section class="card block" aria-labelledby="h-code">
                <div class="block-head">
                  <h2 id="h-code">Κωδικός μέλους</h2>
                  <p class="muted small">Δώσ' τον στον διαχειριστή όταν πληρώνεις συνδρομή με μετρητά ή παραλαμβάνεις δώρο,
                    για να καταχωρηθεί στον δικό σου λογαριασμό. Μην τον δίνεις σε άλλους.</p>
                </div>
                <div class="code-row">
                  <span class="member-code" [class.hidden-code]="!memberCode()" aria-live="polite">
                    {{ memberCode() ? groupCode(memberCode()!) : '**********' }}
                  </span>
                  <button class="btn btn-ghost btn-small" type="button" (click)="toggleMemberCode()" [disabled]="codeLoading()"
                          [attr.aria-label]="memberCode() ? 'Απόκρυψη κωδικού μέλους' : 'Εμφάνιση κωδικού μέλους'">
                    {{ codeLoading() ? 'Φόρτωση…' : memberCode() ? 'Απόκρυψη' : 'Εμφάνιση κωδικού' }}
                  </button>
                </div>
                @if (codeError()) { <p class="error-box" role="alert">{{ codeError() }}</p> }
              </section>

              <!-- Στοιχεία -->
              <form class="card block" [formGroup]="profile" (ngSubmit)="saveProfile()" aria-labelledby="h-profile">
                <div class="block-head">
                  <h2 id="h-profile">Προσωπικά στοιχεία</h2>
                  <p class="muted small">Το όνομα φαίνεται στις ανακοινώσεις και στη λίστα μελών.</p>
                </div>
                <div class="grid">
                  <div class="field">
                    <label for="fullName">Ονοματεπώνυμο</label>
                    <input id="fullName" class="input" formControlName="fullName" autocomplete="name" maxlength="100" />
                    @if (profile.controls.fullName.invalid && profile.controls.fullName.touched) {
                      <span class="field-error">Γράψε το ονοματεπώνυμό σου.</span>
                    }
                  </div>
                  <div class="field">
                    <label for="email">Email</label>
                    <input id="email" class="input" type="email" formControlName="email" autocomplete="email" maxlength="200" />
                    @if (profile.controls.email.invalid && profile.controls.email.touched) {
                      <span class="field-error">Γράψε ένα έγκυρο email.</span>
                    }
                  </div>
                </div>
                @if (emailChanged()) {
                  <div class="notice">
                    <div class="field">
                      <label for="pcur">Τρέχων κωδικός</label>
                      <div class="pw">
                        <input id="pcur" class="input" [type]="show().pcur ? 'text' : 'password'" formControlName="currentPassword" autocomplete="current-password" />
                        <button type="button" class="eye" (click)="toggle('pcur')" [attr.aria-label]="show().pcur ? 'Απόκρυψη κωδικού' : 'Εμφάνιση κωδικού'">{{ show().pcur ? 'Απόκρυψη' : 'Εμφάνιση' }}</button>
                      </div>
                      <span class="muted small">Για λόγους ασφαλείας χρειάζεται ο κωδικός σου για να αλλάξει το email.</span>
                    </div>
                  </div>
                }
                @if (msg().section === 'profile') { <p [class]="msg().ok ? 'success-box' : 'error-box'" role="status">{{ msg().text }}</p> }
                <div class="actions">
                  <button class="btn btn-ghost" type="button" (click)="resetProfile()" [disabled]="!profileDirty() || busy() === 'profile'">Ακύρωση</button>
                  <button class="btn btn-primary" type="submit"
                          [disabled]="profile.invalid || !profileDirty() || (emailChanged() && !profile.controls.currentPassword.value) || busy() === 'profile'">
                    {{ busy() === 'profile' ? 'Αποθήκευση…' : 'Αποθήκευση αλλαγών' }}
                  </button>
                </div>
              </form>
            }

            @case ('subscription') {
              <app-subscription-panel />
            }

            @case ('rewards') {
              <app-rewards-panel />
            }

            @case ('security') {
              <form class="card block" [formGroup]="password" (ngSubmit)="savePassword()" aria-labelledby="h-pass">
                <div class="block-head">
                  <h2 id="h-pass">Αλλαγή κωδικού</h2>
                  <p class="muted small">Διάλεξε έναν κωδικό που δεν χρησιμοποιείς αλλού.</p>
                </div>
                <!-- κρυφό username, ώστε ο password manager να ξέρει για ποιον λογαριασμό είναι -->
                <input type="email" class="sr-only" [value]="auth.user()?.email ?? ''" autocomplete="username" tabindex="-1" aria-hidden="true" readonly />
                <div class="field narrow">
                  <label for="old">Τρέχων κωδικός</label>
                  <div class="pw">
                    <input id="old" class="input" [type]="show().old ? 'text' : 'password'" formControlName="current" autocomplete="current-password" />
                    <button type="button" class="eye" (click)="toggle('old')" [attr.aria-label]="show().old ? 'Απόκρυψη κωδικού' : 'Εμφάνιση κωδικού'">{{ show().old ? 'Απόκρυψη' : 'Εμφάνιση' }}</button>
                  </div>
                </div>
                <div class="grid">
                  <div class="field">
                    <label for="new">Νέος κωδικός</label>
                    <div class="pw">
                      <input id="new" class="input" [type]="show().next ? 'text' : 'password'" formControlName="next" autocomplete="new-password" aria-describedby="strength" />
                      <button type="button" class="eye" (click)="toggle('next')" [attr.aria-label]="show().next ? 'Απόκρυψη κωδικού' : 'Εμφάνιση κωδικού'">{{ show().next ? 'Απόκρυψη' : 'Εμφάνιση' }}</button>
                    </div>
                    @if (strength(); as s) {
                      <div class="meter" [class]="'meter ' + s.cls" aria-hidden="true"><span></span><span></span><span></span><span></span></div>
                      <span id="strength" class="small strength" [class]="'small strength ' + s.cls">Ισχύς: {{ s.label }}</span>
                    } @else {
                      <span id="strength" class="muted small">Τουλάχιστον 8 χαρακτήρες. Βοηθούν κεφαλαία, αριθμοί και σύμβολα.</span>
                    }
                  </div>
                  <div class="field">
                    <label for="rep">Επιβεβαίωση νέου κωδικού</label>
                    <div class="pw">
                      <input id="rep" class="input" [type]="show().next ? 'text' : 'password'" formControlName="repeat" autocomplete="new-password" />
                    </div>
                    @if (password.hasError('mismatch') && password.controls.repeat.dirty) {
                      <span class="field-error">Οι δύο κωδικοί δεν είναι ίδιοι.</span>
                    } @else if (password.controls.repeat.value && !password.hasError('mismatch')) {
                      <span class="small ok">✓ Οι κωδικοί ταιριάζουν</span>
                    }
                  </div>
                </div>
                @if (msg().section === 'password') { <p [class]="msg().ok ? 'success-box' : 'error-box'" role="status">{{ msg().text }}</p> }
                <div class="actions">
                  <button class="btn btn-primary" type="submit" [disabled]="password.invalid || busy() === 'password'">
                    {{ busy() === 'password' ? 'Αλλαγή…' : 'Αλλαγή κωδικού' }}
                  </button>
                </div>
              </form>
            }

            @case ('danger') {
              <section class="card block danger-zone" aria-labelledby="h-del">
                <div class="block-head">
                  <h2 id="h-del">Διαγραφή λογαριασμού</h2>
                  <p class="muted">Ο λογαριασμός και η φωτογραφία σου σβήνονται οριστικά. <strong>Δεν γίνεται αναίρεση.</strong></p>
                </div>
                @if (!confirmDelete()) {
                  <div class="actions start">
                    <button class="btn btn-danger" type="button" (click)="confirmDelete.set(true)">Θέλω να διαγράψω τον λογαριασμό μου</button>
                  </div>
                } @else {
                  <form class="form" [formGroup]="removal" (ngSubmit)="deleteAccount()">
                    <div class="field narrow">
                      <label for="delpw">Γράψε τον κωδικό σου για επιβεβαίωση</label>
                      <input id="delpw" class="input" type="password" formControlName="password" autocomplete="current-password" />
                    </div>
                    @if (msg().section === 'delete') { <p class="error-box" role="alert">{{ msg().text }}</p> }
                    <div class="actions start">
                      <button class="btn btn-ghost" type="button" (click)="cancelDelete()">Ακύρωση</button>
                      <button class="btn btn-danger" type="submit" [disabled]="removal.invalid || busy() === 'delete'">
                        {{ busy() === 'delete' ? 'Διαγραφή…' : 'Οριστική διαγραφή' }}
                      </button>
                    </div>
                  </form>
                }
              </section>
            }
          }
        </div>
      </div>
    </main>
  `,
  styles: `
    .code-row { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
    .member-code { font: 700 22px ui-monospace, monospace; letter-spacing: .1em; padding: 8px 14px; border: 1px solid var(--line); border-radius: 12px; background: var(--bg); }
    .hidden-code { color: var(--muted); }
    .layout { display: grid; grid-template-columns: 280px 1fr; gap: 20px; align-items: start; }
    .side { display: flex; flex-direction: column; gap: 12px; position: sticky; top: 84px; }
    .content { display: flex; flex-direction: column; gap: 16px; min-width: 0; }

    /* Κάρτα με τα στοιχεία του χρήστη */
    .summary { display: flex; flex-direction: column; align-items: center; gap: 6px; text-align: center; padding: 22px 16px; }
    .avatar-wrap { position: relative; margin-bottom: 6px; }
    .cam {
      position: absolute; right: -2px; bottom: -2px;
      width: 30px; height: 30px; border-radius: 50%;
      background: var(--brand); color: #fff; border: 2px solid #fff;
      display: flex; align-items: center; justify-content: center; cursor: pointer;
    }
    .cam:hover { background: var(--brand-dark); }
    .cam:focus-within { outline: 2px solid var(--brand); outline-offset: 2px; }
    .cam.disabled { opacity: 0.55; cursor: not-allowed; }
    .cam svg { width: 16px; height: 16px; fill: none; stroke: currentColor; stroke-width: 2; stroke-linejoin: round; }
    .name { font-size: 17px; }
    .email { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

    /* Καρτέλες */
    .tabs { display: flex; flex-direction: column; gap: 2px; background: var(--card); border-radius: var(--radius); padding: 6px; }
    .tabs button {
      display: flex; align-items: center; gap: 10px;
      min-height: 44px; padding: 0 12px; border: 0; border-radius: 10px;
      background: none; color: var(--ink-2); font-size: 15px; font-weight: 600; text-align: left; cursor: pointer;
    }
    .tabs button:hover { background: var(--bg); }
    .tabs button.active { background: var(--accent-soft); color: var(--brand); font-weight: 800; }
    .tabs button.danger { color: var(--loss-fg); }
    .tabs button.danger.active { background: var(--loss-bg); }
    .tabs svg { width: 20px; height: 20px; flex-shrink: 0; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }

    /* Ενότητες */
    .block { display: flex; flex-direction: column; gap: 16px; padding: 22px 24px; }
    .block-head { display: flex; flex-direction: column; gap: 4px; padding-bottom: 14px; border-bottom: 1px solid var(--line); }
    h2 { font-size: 18px; font-weight: 800; }
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
    .narrow { max-width: calc(50% - 8px); }
    .actions { display: flex; justify-content: flex-end; gap: 10px; flex-wrap: wrap; }
    .actions.start { justify-content: flex-start; }
    .notice { background: var(--accent-soft); border-radius: 12px; padding: 14px; }

    .photo-row { display: flex; align-items: center; gap: 20px; flex-wrap: wrap; }
    .photo-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
    .file-btn { cursor: pointer; }
    .file-btn:focus-within { outline: 2px solid var(--brand); outline-offset: 2px; }
    .file-btn.disabled { opacity: 0.55; cursor: not-allowed; }

    /* Κωδικοί */
    .pw { position: relative; }
    .pw .input { padding-right: 96px; }
    .eye {
      position: absolute; right: 6px; top: 50%; transform: translateY(-50%);
      min-height: 36px; padding: 0 10px; border: 0; border-radius: 8px;
      background: none; color: var(--brand); font-size: 13px; font-weight: 700; cursor: pointer;
    }
    .eye:hover { background: var(--accent-soft); }
    .meter { display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; margin-top: 2px; }
    .meter span { height: 5px; border-radius: 3px; background: var(--line); }
    .meter.s1 span:nth-child(-n + 1), .meter.s0 span:nth-child(-n + 1) { background: var(--loss-fg); }
    .meter.s2 span:nth-child(-n + 2) { background: #c98a00; }
    .meter.s3 span:nth-child(-n + 3) { background: var(--brand-2); }
    .meter.s4 span { background: var(--win-fg); }
    .strength { font-weight: 700; }
    .strength.s0, .strength.s1 { color: var(--loss-fg); }
    .strength.s2 { color: #8a5d00; }
    .strength.s3 { color: var(--brand-2); }
    .strength.s4 { color: var(--win-fg); }
    .ok { color: var(--win-fg); font-weight: 700; }
    .field-error { color: var(--loss-fg); font-size: 13px; font-weight: 600; }

    .danger-zone { border: 1px solid var(--loss-bg); }
    .danger-zone h2 { color: var(--loss-fg); }

    /* Κινητό: μία στήλη, οι καρτέλες γίνονται οριζόντιες */
    @media (max-width: 767px) {
      .layout { grid-template-columns: 1fr; }
      .side { position: static; }
      .tabs { flex-direction: row; overflow-x: auto; }
      .tabs button { flex-shrink: 0; }
      .grid { grid-template-columns: 1fr; }
      .narrow { max-width: none; }
      .block { padding: 18px 16px; }
      .actions > .btn { flex: 1; }
    }
  `,
})
export class Account {
  protected readonly auth = inject(AuthService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  /** ?tab=subscription ανοίγει κατευθείαν μια καρτέλα (π.χ. μετά από πληρωμή). */
  private readonly initialTab = inject(ActivatedRoute).snapshot.queryParamMap.get('tab') as Tab | null;
  protected readonly tab = signal<Tab>(this.initialTab && URL_TABS.includes(this.initialTab) ? this.initialTab : 'profile');
  protected readonly busy = signal<Section | null>(null);
  protected readonly msg = signal<{ section: Section | null; ok: boolean; text: string }>({ section: null, ok: true, text: '' });
  protected readonly show = signal({ pcur: false, old: false, next: false });
  protected readonly confirmDelete = signal(false);
  /** Ο κωδικός μέλους: φορτώνεται μόνο όταν ζητηθεί και κρύβεται ξανά με «Απόκρυψη». */
  protected readonly memberCode = signal<string | null>(null);
  protected readonly codeLoading = signal(false);
  protected readonly codeError = signal('');

  private msgTimer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    this.destroyRef.onDestroy(() => clearTimeout(this.msgTimer));
  }

  protected readonly memberSince = computed(() => {
    const iso = this.auth.user()?.createdAt;
    if (!iso) return '';
    const d = new Date(iso);
    return isNaN(d.getTime()) ? '' : d.toLocaleDateString('el-GR', { month: 'long', year: 'numeric' });
  });

  // ---------- Φόρμες ----------

  protected readonly profile = this.fb.group({
    fullName: [this.auth.user()?.fullName ?? '', [Validators.required, Validators.maxLength(100)]],
    email: [this.auth.user()?.email ?? '', [Validators.required, Validators.email, Validators.maxLength(200)]],
    currentPassword: [''],
  });

  protected readonly password = this.fb.group(
    {
      current: ['', Validators.required],
      next: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      repeat: ['', Validators.required],
    },
    { validators: (g: AbstractControl): ValidationErrors | null => (g.value.next === g.value.repeat ? null : { mismatch: true }) },
  );

  protected readonly removal = this.fb.group({ password: ['', Validators.required] });

  private readonly profileValue = toSignal(this.profile.valueChanges.pipe(map(() => this.profile.getRawValue())), {
    initialValue: this.profile.getRawValue(),
  });

  private readonly newPassword = toSignal(this.password.controls.next.valueChanges, { initialValue: '' });

  protected readonly emailChanged = computed(
    () => this.profileValue().email.trim().toLowerCase() !== (this.auth.user()?.email ?? '').toLowerCase(),
  );
  protected readonly profileDirty = computed(
    () => this.emailChanged() || this.profileValue().fullName.trim() !== this.auth.user()?.fullName,
  );

  /** Απλή εκτίμηση ισχύος: μήκος, κεφαλαία/πεζά, αριθμοί, σύμβολα. */
  protected readonly strength = computed(() => {
    const pw = this.newPassword();
    if (!pw) return null;
    let score = 0;
    if (pw.length >= 8) score++;
    if (pw.length >= 12) score++;
    if (/[a-zα-ω]/.test(pw) && /[A-ZΑ-Ω]/.test(pw)) score++;
    if (/\d/.test(pw)) score++;
    if (/[^\p{L}\d]/u.test(pw)) score++;
    if (pw.length < 8) score = Math.min(score, 1);
    return STRENGTH[Math.min(score, 4)];
  });

  // ---------- Καρτέλες ----------

  protected go(tab: Tab): void {
    this.tab.set(tab);
    this.msg.set({ section: null, ok: true, text: '' });
  }

  protected toggle(field: 'pcur' | 'old' | 'next'): void {
    this.show.update((s) => ({ ...s, [field]: !s[field] }));
  }

  // ---------- Κωδικός μέλους ----------

  protected toggleMemberCode(): void {
    if (this.memberCode()) {
      this.memberCode.set(null);
      return;
    }
    this.codeLoading.set(true);
    this.codeError.set('');
    this.auth.memberCode().subscribe({
      next: (r) => {
        this.codeLoading.set(false);
        this.memberCode.set(r.memberCode);
      },
      error: (e) => {
        this.codeLoading.set(false);
        this.codeError.set(errorMessage(e));
      },
    });
  }

  /** «1234 567 890»: πιο εύκολο να διαβαστεί φωναχτά. */
  protected groupCode(code: string): string {
    return code.replace(/^(\d{4})(\d{3})(\d{3})$/, '$1 $2 $3');
  }

  // ---------- Φωτογραφία ----------

  protected async pickPhoto(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = ''; // για να ξαναδουλέψει αν διαλέξει το ίδιο αρχείο
    if (!file) return;
    this.tab.set('profile');
    if (!file.type.startsWith('image/')) {
      this.setMsg('photo', false, 'Διάλεξε αρχείο εικόνας (JPG, PNG, WebP).');
      return;
    }
    this.busy.set('photo');
    let image: Blob;
    try {
      image = await squareJpeg(file, 256);
    } catch {
      this.busy.set(null);
      this.setMsg('photo', false, 'Δεν διαβάστηκε η εικόνα. Δοκίμασε JPG ή PNG.');
      return;
    }
    this.run('photo', this.auth.uploadAvatar(image), 'Η φωτογραφία αποθηκεύτηκε.');
  }

  protected removePhoto(): void {
    if (!confirm('Αφαίρεση της φωτογραφίας προφίλ;')) return;
    this.run('photo', this.auth.removeAvatar(), 'Η φωτογραφία αφαιρέθηκε.');
  }

  // ---------- Στοιχεία, κωδικός, διαγραφή ----------

  protected saveProfile(): void {
    if (this.profile.invalid) return;
    const { fullName, email, currentPassword } = this.profile.getRawValue();
    this.run(
      'profile',
      this.auth.updateProfile(fullName.trim(), email.trim(), this.emailChanged() ? currentPassword : null),
      'Τα στοιχεία αποθηκεύτηκαν.',
      () => this.resetProfile(),
    );
  }

  /** Επαναφέρει τη φόρμα στα αποθηκευμένα στοιχεία. */
  protected resetProfile(): void {
    const u = this.auth.user();
    this.profile.reset({ fullName: u?.fullName ?? '', email: u?.email ?? '', currentPassword: '' });
  }

  protected savePassword(): void {
    if (this.password.invalid) return;
    const { current, next } = this.password.getRawValue();
    this.run('password', this.auth.changePassword(current, next), 'Ο κωδικός άλλαξε.', () => this.password.reset());
  }

  protected cancelDelete(): void {
    this.confirmDelete.set(false);
    this.removal.reset();
    this.msg.set({ section: null, ok: true, text: '' });
  }

  protected deleteAccount(): void {
    if (this.removal.invalid) return;
    if (!confirm('Σίγουρα θέλεις να διαγράψεις οριστικά τον λογαριασμό σου;')) return;
    this.run('delete', this.auth.deleteAccount(this.removal.getRawValue().password), '');
  }

  private run(section: Section, call: Observable<unknown>, success: string, after?: () => void): void {
    this.busy.set(section);
    this.msg.set({ section: null, ok: true, text: '' });
    call.subscribe({
      next: () => {
        this.busy.set(null);
        if (success) this.setMsg(section, true, success);
        after?.();
      },
      error: (e) => {
        this.busy.set(null);
        this.setMsg(section, false, errorMessage(e));
      },
    });
  }

  /** Τα μηνύματα επιτυχίας σβήνουν μόνα τους μετά από λίγα δευτερόλεπτα· τα λάθη μένουν. */
  private setMsg(section: Section, ok: boolean, text: string): void {
    clearTimeout(this.msgTimer);
    this.msg.set({ section, ok, text });
    if (ok) this.msgTimer = setTimeout(() => this.msg.set({ section: null, ok: true, text: '' }), 4000);
  }
}

/** Κόβει την εικόνα τετράγωνη στο κέντρο και τη μικραίνει σε size×size JPEG (λίγα KB αντί για MB). */
async function squareJpeg(file: File, size: number): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const side = Math.min(bitmap.width, bitmap.height);
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('canvas');
  ctx.drawImage(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side, 0, 0, size, size);
  bitmap.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('toBlob'))), 'image/jpeg', 0.85),
  );
}
