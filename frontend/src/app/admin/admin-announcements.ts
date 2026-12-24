import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi, URLS } from '../core/api.service';
import { errorMessage, posted } from '../core/format';
import { Announcement, NewsSection } from '../core/models';

@Component({
  selector: 'app-admin-announcements',
  imports: [ReactiveFormsModule],
  template: `
    <form class="card form" [formGroup]="form" (ngSubmit)="save()">
      <h2>{{ editing() ? 'Επεξεργασία ανακοίνωσης' : 'Νέα ανακοίνωση' }}</h2>
      <div class="field">
        <label for="section">Ενότητα</label>
        <select id="section" class="input" formControlName="section">
          <option value="TEAM">Ομάδα (σελίδα «Νέα» και αρχική)</option>
          <option value="ACADEMY">Ακαδημία (σελίδα «Ακαδημία»)</option>
        </select>
      </div>
      <div class="field">
        <label for="title">Τίτλος</label>
        <input id="title" class="input" formControlName="title" maxlength="200" />
      </div>
      <div class="field">
        <label for="body">Κείμενο</label>
        <textarea id="body" class="input" formControlName="body"></textarea>
      </div>
      <div class="field">
        <label for="img">Φωτογραφία (σύνδεσμος, προαιρετικά)</label>
        <input id="img" class="input" type="url" formControlName="imageUrl" placeholder="https://…" />
      </div>
      <label class="check"><input type="checkbox" formControlName="pinned" /> Καρφιτσωμένη (εμφανίζεται πρώτη)</label>
      @if (error()) { <p class="error-box" role="alert">{{ error() }}</p> }
      @if (done()) { <p class="success-box" role="status">{{ done() }}</p> }
      <div class="form-actions">
        <button class="btn btn-primary" type="submit" [disabled]="form.invalid || busy()">
          {{ editing() ? 'Αποθήκευση αλλαγών' : 'Δημοσίευση' }}
        </button>
        @if (editing()) {
          <button class="btn btn-ghost" type="button" (click)="cancel()">Άκυρο</button>
        }
      </div>
    </form>

    <h2>Δημοσιευμένες</h2>
    <div class="list">
      @for (a of all(); track a.id) {
        <div class="list-row">
          <div class="info">
            <span class="name">{{ a.title }}</span>
            <span class="muted small">{{ a.section === 'ACADEMY' ? 'Ακαδημία · ' : '' }}{{ a.pinned ? 'Καρφιτσωμένη · ' : '' }}{{ posted(a.createdAt) }}</span>
          </div>
          <div class="row-actions">
            <button class="btn btn-small btn-ghost" type="button" (click)="edit(a)">Επεξεργασία</button>
            <button class="btn btn-small btn-danger" type="button" (click)="remove(a)" [attr.aria-label]="'Διαγραφή: ' + a.title">Διαγραφή</button>
          </div>
        </div>
      } @empty {
        <p class="empty">Δεν υπάρχουν ανακοινώσεις.</p>
      }
    </div>
  `,
  styleUrl: './admin-page.scss',
})
export class AdminAnnouncements {
  private readonly api = inject(AdminApi);

  protected readonly list = httpResource<Announcement[]>(() => URLS.announcements);
  protected readonly academyList = httpResource<Announcement[]>(() => URLS.academyNews);
  /** Και των δύο ενοτήτων, οι νεότερες πρώτες. */
  protected readonly all = computed(() =>
    [...(this.list.value() ?? []), ...(this.academyList.value() ?? [])].sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
  );
  protected readonly editing = signal<Announcement | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal('');
  protected readonly posted = posted;

  protected readonly form = inject(NonNullableFormBuilder).group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    body: ['', Validators.required],
    imageUrl: [''],
    pinned: [false],
    section: ['TEAM' as NewsSection],
  });

  protected edit(a: Announcement): void {
    this.editing.set(a);
    this.form.setValue({ title: a.title, body: a.body, imageUrl: a.imageUrl ?? '', pinned: a.pinned, section: a.section ?? 'TEAM' });
    this.done.set('');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected cancel(): void {
    this.editing.set(null);
    this.form.reset();
  }

  protected save(): void {
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const body = { title: v.title.trim(), body: v.body, imageUrl: v.imageUrl.trim() || null, pinned: v.pinned, section: v.section };
    const current = this.editing();
    this.run(
      current ? this.api.updateAnnouncement(current.id, body) : this.api.createAnnouncement(body),
      current ? 'Οι αλλαγές αποθηκεύτηκαν.' : 'Η ανακοίνωση δημοσιεύτηκε.',
      true,
    );
  }

  protected remove(a: Announcement): void {
    if (!confirm(`Διαγραφή της ανακοίνωσης «${a.title}»; Δεν αναιρείται.`)) return;
    this.run(this.api.deleteAnnouncement(a.id), 'Η ανακοίνωση διαγράφηκε.', this.editing()?.id === a.id);
  }

  private run(call: Observable<unknown>, message: string, resetForm: boolean): void {
    this.busy.set(true);
    this.error.set('');
    this.done.set('');
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(message);
        if (resetForm) this.cancel();
        this.list.reload();
        this.academyList.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
