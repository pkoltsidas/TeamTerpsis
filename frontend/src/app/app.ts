import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `<div class="app-frame"><router-outlet /></div>`,
})
export class App {
  constructor() {
    // Στην εκκίνηση ενημερώνουμε τα στοιχεία του χρήστη (π.χ. αν έγινε admin).
    inject(AuthService).refreshMe();
  }
}
