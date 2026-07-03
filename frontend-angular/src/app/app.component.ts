import { Component } from '@angular/core';

@Component({
  selector: 'app-root',
  template: `
    <div class="app-shell">
      <header class="topbar">
        <h1>Habit Tracker</h1>
        <nav class="nav-links">
          <a routerLink="/today" routerLinkActive="active">Ma journée</a>
          <a routerLink="/explore" routerLinkActive="active">Explorer</a>
          <a routerLink="/create" routerLinkActive="active">Ajouter</a>
        </nav>
      </header>
      <router-outlet></router-outlet>
    </div>
  `,
  styles: [
    `.app-shell { max-width: 1100px; margin: 32px auto; padding: 16px; font-family: Arial, sans-serif; }
     .topbar { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 18px; }
     h1 { color: #2563eb; margin: 0; }
     .nav-links { display: flex; gap: 10px; flex-wrap: wrap; }
     .nav-links a { text-decoration: none; color: #374151; padding: 8px 12px; border-radius: 999px; }
     .nav-links a.active { background: #dbeafe; color: #1d4ed8; }
    `
  ]
})
export class AppComponent {}
