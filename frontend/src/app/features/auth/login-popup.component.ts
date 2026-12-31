import { ChangeDetectorRef, Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService, LoginRequest } from '../../core/auth/auth.service';
import { GoogleSignInService } from '../../core/auth/google-sign-in.service';
import { AuthConfig } from '../../core/models/user.model';
import { errorText } from '../../core/services/platform.service';

/** Login on top of any page: Google's box at the top right, and a popup when someone asks to log in. */
@Component({
  selector: 'app-login-popup',
  standalone: true,
  imports: [RouterLink],
  template: `
    <dialog #popup class="popup" aria-labelledby="login-title" (close)="auth.closeLogin()" (click)="closeOutside($event)">
      @if (request) {
        <div class="popup__body stack">
          <button type="button" class="popup__close" aria-label="Close" (click)="popup.close()">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M18 6 6 18M6 6l12 12"/></svg>
          </button>
          <h2 id="login-title">Log in to TechCounsel</h2>
          @if (request.returnUrl.startsWith('/checkout')) {
            <p>Log in to continue. Your program is saved and opens next.</p>
          } @else {
            <p>Use your Google account. If you are new, we create your account for you.</p>
          }
          @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
          @if (finishing) { <p role="status">Logging you in...</p> }

          <div class="stack" [hidden]="finishing">
            @if (config?.googleClientId) { <div #googleButton class="google"></div> }
            @for (provider of config?.providers; track provider.id) {
              <button type="button" class="btn btn-block provider" (click)="continueWith(provider.id)">
                Continue with {{ provider.name }}
              </button>
            }
            @if (config && !config.googleClientId && !config.providers.length) {
              <p>Login is not open yet. Please come back later.</p>
            }
          </div>
          <p class="muted">By continuing you accept our <a class="text-link" routerLink="/terms" (click)="popup.close()">terms</a>
            and <a class="text-link" routerLink="/privacy" (click)="popup.close()">privacy notice</a>.</p>
        </div>
      }
    </dialog>
  `,
  styles: [`
    .popup { width: min(420px, calc(100vw - 2rem)); margin: auto; padding: 0; border: 0; border-radius: 16px; color: var(--color-text); background: #fff; box-shadow: 0 24px 64px rgba(15, 23, 42, 0.28); }
    .popup::backdrop { background: rgba(15, 23, 42, 0.55); }
    .popup__body { position: relative; padding: 2rem 1.5rem 1.5rem; text-align: center; }
    .popup__body h2 { margin: 0; padding: 0 2rem; font-size: 1.5rem; }
    .popup__close { position: absolute; top: 0.75rem; right: 0.75rem; display: grid; place-items: center; width: 40px; height: 40px; border: 0; border-radius: 8px; background: none; color: var(--color-text-light); cursor: pointer; }
    .popup__close:hover { background: var(--color-surface); color: var(--color-text); }
    /* Keeps the popup still while Google's button loads */
    .google { display: flex; justify-content: center; min-height: 44px; }
    .provider { background: #fff; border: 1px solid var(--color-border); color: var(--color-text); }
    .provider:hover { border-color: var(--color-primary); background: var(--color-surface); }
  `]
})
export class LoginPopupComponent implements OnInit {
  @ViewChild('popup', { static: true }) popup!: ElementRef<HTMLDialogElement>;
  @ViewChild('googleButton') googleButton?: ElementRef<HTMLElement>;

  request: LoginRequest | null = null;
  config: AuthConfig | null = null;
  error = '';
  finishing = false;

  constructor(
    readonly auth: AuthService,
    private google: GoogleSignInService,
    private router: Router,
    private changes: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.google.listen((answer) => this.finish(this.auth.loginWithGoogle(answer)));
    this.auth.loginRequest$.subscribe((request) => (request ? this.open(request) : this.close()));
    this.auth.account$.subscribe((account) => account && this.google.hideBox());
    this.offerBox();
  }

  closeOutside(event: MouseEvent): void {
    if (event.target === this.popup.nativeElement) {
      this.popup.nativeElement.close();
    }
  }

  async continueWith(providerId: string): Promise<void> {
    await this.auth.startProviderLogin(providerId, this.request?.returnUrl ?? '/');
  }

  /** Only an extra: when it cannot show, people still have the Login button. */
  private async offerBox(): Promise<void> {
    const wanted = () => !this.auth.isLoggedIn() && !this.request;
    if (!wanted()) {
      return;
    }
    try {
      const { googleClientId } = await this.loadConfig();
      if (googleClientId) {
        await this.google.showBox(googleClientId, wanted);
      }
    } catch {
      // The popup explains the problem if someone asks to log in
    }
  }

  private async open(request: LoginRequest): Promise<void> {
    this.request = request;
    this.error = request.error ?? '';
    this.finishing = false;
    this.google.hideBox();
    this.changes.detectChanges();
    if (!this.popup.nativeElement.open) {
      this.popup.nativeElement.showModal();
    }
    if (request.code) {
      this.finish(this.auth.finishProviderLogin(request.code));
    }
    try {
      await this.loadConfig();
    } catch {
      this.error = 'We could not open the login right now. Please try again in a moment.';
      return;
    }
    this.changes.detectChanges();
    if (this.config?.googleClientId && this.googleButton) {
      try {
        await this.google.showButton(this.googleButton.nativeElement, this.config.googleClientId);
      } catch {
        this.error = 'Google login did not load. Check your internet or ad blocker, then refresh this page.';
      }
    }
  }

  private close(): void {
    this.request = null;
    if (this.popup.nativeElement.open) {
      this.popup.nativeElement.close();
    }
  }

  private async finish(login: Promise<void>): Promise<void> {
    this.finishing = true;
    this.error = '';
    try {
      await login;
      // From the box people stay on the page they are reading
      const next = this.request?.returnUrl ?? this.router.url;
      this.auth.closeLogin();
      if (next !== this.router.url) {
        await this.router.navigateByUrl(next);
      }
    } catch (err) {
      if (this.request) {
        this.error = errorText(err);
      } else {
        this.auth.login(this.router.url, { error: errorText(err) });
      }
    } finally {
      this.finishing = false;
    }
  }

  private async loadConfig(): Promise<AuthConfig> {
    return (this.config ??= await firstValueFrom(this.auth.getConfig()));
  }
}
