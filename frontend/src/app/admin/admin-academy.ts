import { Component, computed, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { AdminAcademyCoaches } from './admin-academy-coaches';
import { AdminAcademyGroups } from './admin-academy-groups';
import { AdminAcademyMatches } from './admin-academy-matches';
import { AdminAcademySettings } from './admin-academy-settings';

type Tab = 'groups' | 'coaches' | 'matches' | 'settings';

/**
 * Ακαδημία, σε 4 καρτέλες: τμήματα (με τις ώρες προπονήσεων), προπονητές, αγώνες, ρυθμίσεις σελίδας.
 * Η καρτέλα μένει στο URL (?tab=coaches). Κανένα στοιχείο των παιδιών· οι εγγραφές γίνονται αλλού.
 */
@Component({
  selector: 'app-admin-academy',
  imports: [AdminAcademyGroups, AdminAcademyCoaches, AdminAcademyMatches, AdminAcademySettings],
  template: `
    <div class="segmented" role="tablist" aria-label="Ακαδημία">
      @for (t of tabs; track t.value) {
        <button type="button" role="tab" [class.active]="current() === t.value" [attr.aria-selected]="current() === t.value"
                (click)="go(t.value)">{{ t.label }}</button>
      }
    </div>
    @switch (current()) {
      @case ('groups') { <app-admin-academy-groups /> }
      @case ('coaches') { <app-admin-academy-coaches /> }
      @case ('matches') { <app-admin-academy-matches /> }
      @case ('settings') { <app-admin-academy-settings /> }
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: 16px; }
    .segmented button { padding: 0 8px; }
  `,
})
export class AdminAcademy {
  private readonly router = inject(Router);

  /** Από το URL: ?tab=groups|coaches|matches|settings */
  readonly tab = input<string>();

  protected readonly tabs: { value: Tab; label: string }[] = [
    { value: 'groups', label: 'Τμήματα' },
    { value: 'coaches', label: 'Προπονητές' },
    { value: 'matches', label: 'Αγώνες' },
    { value: 'settings', label: 'Ρυθμίσεις' },
  ];

  protected readonly current = computed<Tab>(() => this.tabs.find((t) => t.value === this.tab())?.value ?? 'groups');

  protected go(tab: Tab): void {
    this.router.navigate([], { queryParams: { tab }, replaceUrl: true });
  }
}
