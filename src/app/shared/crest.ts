import { Component, computed, input } from '@angular/core';
import { initials } from '../core/format';
import { Team } from '../core/models';

/** Το σήμα μιας ομάδας: το λογότυπό της, ή τα αρχικά της σε κύκλο. */
@Component({
  selector: 'app-crest',
  template: `
    <span class="crest" [class.ours]="team().ourTeam" [style.width.px]="size()" [style.height.px]="size()"
          [style.font-size.px]="size() * 0.34" aria-hidden="true">
      @if (team().logoUrl) {
        <img [src]="team().logoUrl" alt="" />
      } @else {
        {{ letters() }}
      }
    </span>
  `,
  styles: `:host { display: inline-flex; }`,
})
export class Crest {
  readonly team = input.required<Team>();
  readonly size = input(44);
  protected readonly letters = computed(() => initials(this.team().name));
}
