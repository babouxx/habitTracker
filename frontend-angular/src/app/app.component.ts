import { Component } from '@angular/core';

@Component({
  selector: 'app-root',
  template: `
    <div class="app-shell">
      <h1>Habit Tracker Angular</h1>
      <app-task-list></app-task-list>
    </div>
  `,
  styles: [
    `.app-shell { max-width: 900px; margin: 32px auto; padding: 16px; font-family: Arial, sans-serif; }
     h1 { color: #2563eb; margin-bottom: 18px; }
    `
  ]
})
export class AppComponent {}
