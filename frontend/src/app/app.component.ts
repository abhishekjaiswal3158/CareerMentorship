import { ViewportScroller } from '@angular/common';
import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { LoginPopupComponent } from './features/auth/login-popup.component';
import { NavbarComponent } from './shared/components/navbar/navbar.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, NavbarComponent, LoginPopupComponent],
  template: `
    <app-navbar></app-navbar>
    <main class="main-content">
      <router-outlet></router-outlet>
    </main>
    <app-login-popup></app-login-popup>
  `,
  styles: [`
    .main-content {
      min-height: 100vh;
    }
  `]
})
export class AppComponent {
  title = 'TechCounsel';

  constructor(viewportScroller: ViewportScroller) {
    // Keeps section headings clear of the fixed 73px menu bar
    viewportScroller.setOffset([0, 73]);
  }
}
