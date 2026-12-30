import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { errorText, safeReturnUrl } from '../../core/services/platform.service';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="page">
      <div class="container page-slim">
        <div class="page-head">
          <h1>{{ creating ? 'Create your account' : 'Log in' }}</h1>
          @if (returnUrl.startsWith('/checkout')) {
            <p>{{ creating ? 'Create an account' : 'Log in' }} to continue. Your program is saved and opens next.</p>
          }
        </div>

        @if (microsoft) {
          <div class="panel"><button type="button" class="btn btn-primary btn-block" (click)="auth.login(returnUrl)">Continue</button></div>
        } @else {
          <form class="panel stack" (ngSubmit)="submit()">
            @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
            @if (creating) {
              <div class="field">
                <label for="name">Full name</label>
                <input id="name" name="name" [(ngModel)]="name" autocomplete="name" required maxlength="150">
              </div>
            }
            <div class="field">
              <label for="email">Email</label>
              <input id="email" name="email" type="email" [(ngModel)]="email" autocomplete="email" required maxlength="200">
            </div>
            <div class="field">
              <label for="password">Password</label>
              <input id="password" name="password" [type]="showPassword ? 'text' : 'password'" [(ngModel)]="password"
                     [autocomplete]="creating ? 'new-password' : 'current-password'" required maxlength="72"
                     [attr.aria-describedby]="creating ? 'password-help' : null">
              @if (creating) { <small id="password-help">Use at least 10 characters.</small> }
            </div>
            <label class="check"><input type="checkbox" name="show" [(ngModel)]="showPassword"> Show password</label>
            <button type="submit" class="btn btn-primary btn-block" [disabled]="busy">
              {{ busy ? 'Please wait' : creating ? 'Create account' : 'Log in' }}
            </button>
            @if (creating) {
              <p class="muted">By creating an account you accept our <a class="text-link" routerLink="/terms">terms</a>
                and <a class="text-link" routerLink="/privacy">privacy notice</a>.</p>
            }
          </form>
          <p class="muted">
            {{ creating ? 'Already have an account?' : 'New here?' }}
            <button type="button" class="text-link" (click)="creating = !creating; error = ''">
              {{ creating ? 'Log in' : 'Create an account' }}
            </button>
          </p>
        }
      </div>
    </div>
  `
})
export class LoginComponent implements OnInit {
  creating = false;
  name = '';
  email = '';
  password = '';
  showPassword = false;
  busy = false;
  error = '';
  returnUrl = '/dashboard';
  readonly microsoft = this.auth.isConfigured();

  constructor(readonly auth: AuthService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    const query = this.route.snapshot.queryParamMap;
    this.returnUrl = safeReturnUrl(query.get('returnUrl'));
    if (this.auth.isLoggedIn()) {
      this.router.navigateByUrl(this.returnUrl);
    }
  }

  async submit(): Promise<void> {
    if (!this.email.trim() || !this.password || (this.creating && !this.name.trim())) {
      this.error = 'Please fill in every field.';
      return;
    }
    if (this.creating && this.password.length < 10) {
      this.error = 'Use at least 10 characters for the password.';
      return;
    }
    this.busy = true;
    this.error = '';
    try {
      if (this.creating) {
        await this.auth.register(this.name, this.email, this.password);
      } else {
        await this.auth.loginWithPassword(this.email, this.password);
      }
      await this.router.navigateByUrl(this.returnUrl);
    } catch (err) {
      this.error = errorText(err);
    } finally {
      this.busy = false;
    }
  }
}
