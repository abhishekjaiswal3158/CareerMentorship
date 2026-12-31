import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, firstValueFrom, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { AssessmentHistoryItem, AuthConfig, SignedInAccount, UserProfile } from '../models/user.model';
import { safeReturnUrl } from '../services/platform.service';
import { GoogleAnswer, base64Url } from './google-sign-in.service';

const TOKEN_KEY = 'techcounsel.session';
const VERIFIER_KEY = 'techcounsel.verifier';
const RETURN_KEY = 'techcounsel.returnUrl';

/** Someone needs to log in. Afterwards returnUrl opens. */
export interface LoginRequest {
  returnUrl: string;
  /** One-time code from a redirect service such as Keycloak */
  code?: string;
  error?: string;
}

/** The server confirms who someone is, with Google or another service. Here we only keep its session. */
@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly apiBase = `${environment.apiUrl}/api/v1/auth`;

  private readonly accountSubject = new BehaviorSubject<SignedInAccount | null>(null);
  private readonly profileSubject = new BehaviorSubject<UserProfile | null>(null);

  private readonly loginSubject = new BehaviorSubject<LoginRequest | null>(null);

  readonly loginRequest$ = this.loginSubject.asObservable();
  readonly account$ = this.accountSubject.asObservable();
  readonly profile$ = this.profileSubject.asObservable();

  constructor(private http: HttpClient, private router: Router) {}

  /** Runs once, before the first page opens. */
  initialize(): void {
    this.restoreSession();
  }

  isLoggedIn(): boolean {
    return this.accountSubject.value !== null;
  }

  getActiveAccount(): SignedInAccount | null {
    return this.accountSubject.value;
  }

  getDisplayName(): string {
    const account = this.accountSubject.value;
    return this.profileSubject.value?.displayName || account?.name || account?.username || 'Member';
  }

  getInitials(): string {
    const parts = this.getDisplayName().trim().split(/\s+/);
    const letters = parts.length >= 2 ? parts[0][0] + parts[parts.length - 1][0] : parts[0].slice(0, 2);
    return letters.toUpperCase() || 'U';
  }

  /** Which ways of signing in the server offers. */
  getConfig(): Observable<AuthConfig> {
    return this.http.get<{ data: AuthConfig }>(`${this.apiBase}/config`).pipe(map((res) => res.data));
  }

  /** Opens the login popup on the current page. */
  login(returnUrl: string | null = this.router.url, more: Pick<LoginRequest, 'code' | 'error'> = {}): void {
    this.loginSubject.next({ returnUrl: safeReturnUrl(returnUrl), ...more });
  }

  closeLogin(): void {
    if (this.loginSubject.value) {
      this.loginSubject.next(null);
    }
  }

  /** Leaves for a service such as Keycloak. It sends the person back to /login with a one-time code. */
  async startProviderLogin(providerId: string, returnUrl: string): Promise<void> {
    const verifier = base64Url(crypto.getRandomValues(new Uint8Array(32)));
    const hash = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
    sessionStorage.setItem(VERIFIER_KEY, verifier);
    sessionStorage.setItem(RETURN_KEY, returnUrl);
    window.location.assign(
      `${this.apiBase}/oauth2/start/${encodeURIComponent(providerId)}?challenge=${base64Url(new Uint8Array(hash))}`
    );
  }

  /** The page to open after coming back from a service. It works once. */
  takeReturnUrl(): string | null {
    const url = sessionStorage.getItem(RETURN_KEY);
    sessionStorage.removeItem(RETURN_KEY);
    return url;
  }

  async finishProviderLogin(code: string): Promise<void> {
    const verifier = sessionStorage.getItem(VERIFIER_KEY) ?? '-';
    sessionStorage.removeItem(VERIFIER_KEY);
    await this.startSession(this.http.post<any>(`${this.apiBase}/session`, { code, verifier }));
  }

  /** Google's window has said who the person is. The server checks that before it starts a session. */
  async loginWithGoogle(answer: GoogleAnswer): Promise<void> {
    await this.startSession(this.http.post<any>(`${this.apiBase}/google`, answer));
  }

  logout(): void {
    this.clearSession();
    this.router.navigateByUrl('/');
  }

  /** The server no longer accepts this session. */
  endExpiredSession(): void {
    if (this.isLoggedIn()) {
      // A page that is still opening is the one the person wants
      const page = this.router.getCurrentNavigation()?.extractedUrl.toString() ?? this.router.url;
      this.clearSession();
      // The open page may be private, so it must not stay behind the popup
      this.router.navigateByUrl('/').then(() => this.login(page, { error: 'Your login has ended. Please log in again.' }));
    }
  }

  getAccessToken(): string | null {
    return this.readToken();
  }

  fetchProfile(): Observable<UserProfile | null> {
    if (!this.isLoggedIn()) {
      this.profileSubject.next(null);
      return of(null);
    }

    return this.http.get<any>(`${this.apiBase}/me`).pipe(
      map((res) => {
        this.profileSubject.next(res.data);
        return res.data as UserProfile;
      }),
      catchError(() => of(null))
    );
  }

  getMyAssessments(): Observable<AssessmentHistoryItem[]> {
    return this.http.get<any>(`${this.apiBase}/my-assessments`).pipe(
      map((res) => (res && res.data ? res.data : (Array.isArray(res) ? res : [])) as AssessmentHistoryItem[])
    );
  }

  private async startSession(request: Observable<any>): Promise<void> {
    const token = (await firstValueFrom(request)).data.token as string;
    localStorage.setItem(TOKEN_KEY, token);
    this.showAccount(token);
    await firstValueFrom(this.fetchProfile());
  }

  private restoreSession(): void {
    const token = this.readToken();
    if (token) {
      this.showAccount(token);
      this.fetchProfile().subscribe();
    }
  }

  private showAccount(token: string): void {
    const claims = this.readClaims(token);
    this.accountSubject.next({ username: claims['email'] ?? '', name: claims['name'] });
  }

  private clearSession(): void {
    localStorage.removeItem(TOKEN_KEY);
    this.accountSubject.next(null);
    this.profileSubject.next(null);
  }

  private readToken(): string | null {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) {
      return null;
    }
    try {
      if (Number(this.readClaims(token)['exp']) * 1000 > Date.now()) {
        return token;
      }
    } catch {
      // Damaged token: remove it below
    }
    localStorage.removeItem(TOKEN_KEY);
    return null;
  }

  private readClaims(token: string): Record<string, any> {
    const part = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const bytes = Uint8Array.from(atob(part), c => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  }
}
