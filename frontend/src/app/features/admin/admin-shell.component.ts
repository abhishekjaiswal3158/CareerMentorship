import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="page">
      <div class="container">
        <div class="page-head"><h1>Admin</h1></div>
        <nav class="tabs" aria-label="Admin">
          @for (t of tabs; track t.path) {
            <a [routerLink]="t.path" routerLinkActive="active" ariaCurrentWhenActive="page">{{ t.name }}</a>
          }
        </nav>
        <router-outlet></router-outlet>
      </div>
    </div>
  `,
  styles: [`
    .tabs { display: flex; gap: 0.25rem; overflow-x: auto; border-bottom: 1px solid var(--color-border); margin-bottom: 1.5rem; }
    .tabs a { padding: 0.75rem 0.9rem; white-space: nowrap; font-weight: 500; color: var(--color-text-light); border-bottom: 3px solid transparent; }
    .tabs a:hover { color: var(--color-primary-dark); }
    .tabs a:focus-visible { outline-offset: -3px; }
    .tabs a.active { color: var(--color-primary-dark); border-color: var(--color-primary); font-weight: 600; }
  `]
})
export class AdminShellComponent {
  readonly tabs = [
    { path: 'leads', name: 'Leads' }, { path: 'enrollments', name: 'Students and orders' },
    { path: 'programs', name: 'Programs' }, { path: 'services', name: 'Premium service' },
    { path: 'mentors', name: 'Mentors' }, { path: 'reports', name: 'Reports' }, { path: 'privacy', name: 'Data requests' }
  ];
}
