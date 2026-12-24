import { Component, computed, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { normalizeName } from '../core/format';

let nextId = 0;

/**
 * Πεδίο κειμένου με προτάσεις ονομάτων (αντί για <datalist>): το φίλτρο αγνοεί πεζά/κεφαλαία και τόνους,
 * οπότε «κωστ» βρίσκει τον «Κώστας Αντωνίου». Δουλεύει με formControlName / ngModel.
 */
@Component({
  selector: 'app-name-combobox',
  template: `
    <input class="input" type="text" role="combobox" autocomplete="off" aria-autocomplete="list"
           [id]="inputId()" [placeholder]="placeholder()" [attr.maxlength]="maxlength()" [value]="value()" [disabled]="disabled()"
           [attr.aria-invalid]="invalid() || null" [attr.aria-expanded]="showList()" [attr.aria-controls]="listId"
           [attr.aria-activedescendant]="showList() && active() >= 0 ? listId + '-' + active() : null"
           (input)="onInput($any($event.target).value)" (focus)="open.set(true)" (click)="open.set(true)"
           (blur)="onBlur()" (keydown)="onKey($event)" />
    @if (showList()) {
      <ul class="options" role="listbox" [id]="listId">
        @for (n of matches(); track n; let i = $index) {
          <li role="option" [id]="listId + '-' + i" [class.active]="i === active()" [attr.aria-selected]="i === active()"
              (mousedown)="$event.preventDefault(); pick(n)">{{ n }}</li>
        }
      </ul>
    }
  `,
  styles: `
    :host { display: block; position: relative; }
    input { width: 100%; }
    .options {
      position: absolute; z-index: 30; top: calc(100% + 4px); left: 0; right: 0;
      margin: 0; padding: 4px; list-style: none; max-height: 260px; overflow-y: auto;
      background: var(--card); border: 1px solid var(--input-line); border-radius: 12px;
      box-shadow: 0 8px 24px rgb(10 22 48 / 0.14);
    }
    li { padding: 10px 12px; border-radius: 8px; cursor: pointer; font-size: 15px; color: var(--ink); }
    li.active, li:hover { background: var(--accent-soft); }
  `,
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => NameCombobox), multi: true }],
})
export class NameCombobox implements ControlValueAccessor {
  readonly names = input.required<string[]>();
  readonly inputId = input('');
  readonly placeholder = input('');
  readonly maxlength = input<number | null>(80);
  readonly invalid = input(false);

  protected readonly listId = `name-combo-${nextId++}`;
  protected readonly value = signal('');
  protected readonly disabled = signal(false);
  protected readonly open = signal(false);
  protected readonly active = signal(-1);

  protected readonly matches = computed(() => {
    const q = normalizeName(this.value());
    const all = this.names();
    const found = q ? all.filter((n) => normalizeName(n).includes(q)) : all;
    // Δεν χρειάζεται λίστα αν γράφτηκε ήδη ακριβώς το μόνο όνομα που ταιριάζει.
    return found.length === 1 && normalizeName(found[0]) === q ? [] : found;
  });
  protected readonly showList = computed(() => this.open() && this.matches().length > 0);

  private onChange: (v: string) => void = () => {};
  private onTouched: () => void = () => {};

  writeValue(v: string | null): void { this.value.set(v ?? ''); }
  registerOnChange(fn: (v: string) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(d: boolean): void { this.disabled.set(d); }

  protected onInput(v: string): void {
    this.value.set(v);
    this.open.set(true);
    this.active.set(-1);
    this.onChange(v);
  }

  protected pick(name: string): void {
    this.value.set(name);
    this.onChange(name);
    this.open.set(false);
    this.active.set(-1);
  }

  protected onBlur(): void {
    this.open.set(false);
    this.active.set(-1);
    this.onTouched();
  }

  protected onKey(e: KeyboardEvent): void {
    const count = this.matches().length;
    switch (e.key) {
      case 'ArrowDown':
        e.preventDefault();
        this.open.set(true);
        if (count) this.active.set((this.active() + 1) % count);
        break;
      case 'ArrowUp':
        e.preventDefault();
        if (count) this.active.set(this.active() <= 0 ? count - 1 : this.active() - 1);
        break;
      case 'Enter':
        if (this.showList() && this.active() >= 0) {
          e.preventDefault();
          this.pick(this.matches()[this.active()]);
        }
        break;
      case 'Escape':
        if (this.showList()) {
          e.preventDefault();
          this.open.set(false);
        }
        break;
    }
  }
}
