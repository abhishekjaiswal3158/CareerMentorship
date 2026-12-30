import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { MsalBroadcastService, MsalService } from '@azure/msal-angular';
import {
  AccountInfo,
  EventMessage,
  EventType,
  InteractionStatus
} from '@azure/msal-browser';
import { BehaviorSubject, Observable, firstValueFrom, of } from 'rxjs';
import { catchError, filter, map } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { Router } from '@angular/router';
import { AssessmentHistoryItem, UserProfile } from '../models/user.model';
import { safeReturnUrl } from '../services/platform.service';
import { getResolvedMsalSettings } from './auth.config';

/** What the site needs to know about whoever is signed in, with Microsoft or with email and password. */
export type SignedInAccount = Pick<AccountInfo, 'username' | 'name' | 'localAccountId'>;

const LOCAL_TOKEN_KEY = 'techcounsel.session';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly apiBase = `${environment.apiUrl}/api/v1/auth`;
  private initialized = false;

  private readonly accountSubject = new BehaviorSubject<SignedInAccount | null>(null);
  private readonly profileSubject = new BehaviorSubject<UserProfile | null>(null);
  private readonly authNoticeSubject = new BehaviorSubject<string | null>(null);

  readonly account$ = this.accountSubject.asObservable();
  readonly profile$ = this.profileSubject.asObservable();
  readonly authNotice$ = this.authNoticeSubject.asObservable();

  constructor(
    private msalService: MsalService,
    private msalBroadcastService: MsalBroadcastService,
    private http: HttpClient,
    private router: Router
  ) {}

  isConfigured(): boolean {
    return getResolvedMsalSettings().configured;
  }

  isLoggedIn(): boolean {
    return this.accountSubject.value !== null;
  }

  isAdmin(): boolean {
    return Boolean(this.profileSubject.value?.admin);
  }

  getActiveAccount(): SignedInAccount | null {
    return this.accountSubject.value;
  }

  getDisplayName(): string {
    const profile = this.profileSubject.value;
    if (profile?.displayName) {
      return profile.displayName;
    }
    const account = this.accountSubject.value;
    return account?.name || account?.username || 'Member';
  }

  getInitials(): string {
    const name = this.getDisplayName().trim();
    if (!name) return 'U';
    const parts = name.split(/\s+/);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return name.slice(0, 2).toUpperCase();
  }

  clearNotice(): void {
    this.authNoticeSubject.next(null);
  }

  async initialize(): Promise<void> {
    if (this.initialized) {
      return;
    }
    this.initialized = true;

    if (!this.isConfigured()) {
      this.restoreLocalSession();
      return;
    }

    await this.msalService.instance.initialize();
    const redirectResult = await this.msalService.instance.handleRedirectPromise().catch((err) => {
      this.authNoticeSubject.next(
        'Sign-in did not complete: ' + (err?.errorMessage || err?.message || 'Unknown authentication error.')
      );
      return null;
    });

    if (redirectResult?.account) {
      this.msalService.instance.setActiveAccount(redirectResult.account);
    }

    this.syncActiveAccount();

    this.msalBroadcastService.msalSubject$
      .pipe(filter((msg: EventMessage) =>
        msg.eventType === EventType.LOGIN_SUCCESS
        || msg.eventType === EventType.LOGOUT_SUCCESS
        || msg.eventType === EventType.ACCOUNT_ADDED
        || msg.eventType === EventType.ACCOUNT_REMOVED
      ))
      .subscribe(() => this.syncActiveAccount());

    this.msalBroadcastService.inProgress$
      .pipe(filter((status: InteractionStatus) => status === InteractionStatus.None))
      .subscribe(() => this.syncActiveAccount());
  }

  /** Opens the login page, or Microsoft sign-in where that is set up, then comes back to returnUrl. */
  login(returnUrl = this.router.url): void {
    if (!this.isConfigured()) {
      this.router.navigate(['/login'], { queryParams: { returnUrl: safeReturnUrl(returnUrl) } });
      return;
    }

    this.clearNotice();
    const settings = getResolvedMsalSettings();
    const scopes = settings.apiScope
      ? ['openid', 'profile', 'email', settings.apiScope]
      : ['openid', 'profile', 'email'];

    this.msalService.loginRedirect({ scopes, redirectStartPage: window.location.origin + returnUrl });
  }

  logout(): void {
    this.profileSubject.next(null);
    this.accountSubject.next(null);

    if (!this.isConfigured()) {
      localStorage.removeItem(LOCAL_TOKEN_KEY);
      this.router.navigateByUrl('/');
      return;
    }

    const activeAccount =
      this.msalService.instance.getActiveAccount() || this.msalService.instance.getAllAccounts()[0];
    this.msalService.logoutRedirect({
      account: activeAccount,
      postLogoutRedirectUri: getResolvedMsalSettings().postLogoutRedirectUri
    });
  }

  async getAccessToken(interactiveOnRequired = false): Promise<string | null> {
    if (!this.isConfigured()) {
      return this.readLocalToken();
    }

    const account =
      this.msalService.instance.getActiveAccount() || this.msalService.instance.getAllAccounts()[0];
    if (!account) {
      return null;
    }

    const settings = getResolvedMsalSettings();
    const scopes = settings.apiScope ? [settings.apiScope] : ['openid', 'profile'];

    try {
      const result = await firstValueFrom(
        this.msalService.acquireTokenSilent({
          account,
          scopes
        })
      );
      return result.accessToken || result.idToken || null;
    } catch {
      if (interactiveOnRequired) {
        this.msalService.acquireTokenRedirect({ account, scopes });
      }
      return null;
    }
  }

  fetchProfile(): Observable<UserProfile | null> {
    if (!this.isLoggedIn()) {
      this.profileSubject.next(null);
      return of(null);
    }

    return this.http.get<any>(`${this.apiBase}/me`).pipe(
      map((res) => (res && res.data ? res.data : res) as UserProfile),
      map((profile) => {
        this.profileSubject.next(profile);
        return profile;
      }),
      catchError(() => of(null))
    );
  }

  getMyAssessments(): Observable<AssessmentHistoryItem[]> {
    return this.http.get<any>(`${this.apiBase}/my-assessments`).pipe(
      map((res) => (res && res.data ? res.data : (Array.isArray(res) ? res : [])) as AssessmentHistoryItem[])
    );
  }

  async loginWithPassword(email: string, password: string): Promise<void> {
    await this.startLocalSession(this.http.post<any>(`${this.apiBase}/login`, { email, password }));
  }

  async register(name: string, email: string, password: string): Promise<void> {
    await this.startLocalSession(this.http.post<any>(`${this.apiBase}/register`, { name, email, password }));
  }

  /** The server no longer accepts this session. */
  endExpiredSession(): void {
    if (this.isConfigured() || !this.isLoggedIn()) {
      return;
    }
    localStorage.removeItem(LOCAL_TOKEN_KEY);
    this.accountSubject.next(null);
    this.profileSubject.next(null);
    this.login();
  }

  private async startLocalSession(request: Observable<any>): Promise<void> {
    const token = (await firstValueFrom(request)).data.token as string;
    localStorage.setItem(LOCAL_TOKEN_KEY, token);
    this.restoreLocalSession();
    await firstValueFrom(this.fetchProfile());
  }

  private restoreLocalSession(): void {
    const token = this.readLocalToken();
    if (!token) {
      return;
    }
    const claims = this.readClaims(token);
    this.accountSubject.next({ username: claims['email'], name: claims['name'], localAccountId: claims['sub'] });
    this.fetchProfile().subscribe();
  }

  private readLocalToken(): string | null {
    const token = localStorage.getItem(LOCAL_TOKEN_KEY);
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
    localStorage.removeItem(LOCAL_TOKEN_KEY);
    return null;
  }

  private readClaims(token: string): Record<string, any> {
    const part = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const bytes = Uint8Array.from(atob(part), c => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  }

  private syncActiveAccount(): void {
    const existing = this.msalService.instance.getActiveAccount();
    const accounts = this.msalService.instance.getAllAccounts();
    const active = existing || (accounts.length > 0 ? accounts[0] : null);
    if (active && !existing) {
      this.msalService.instance.setActiveAccount(active);
    }

    const prevSub = this.accountSubject.value?.localAccountId;
    const nextSub = active?.localAccountId;
    this.accountSubject.next(active);

    if (active && prevSub !== nextSub) {
      this.fetchProfile().subscribe();
    } else if (!active) {
      this.profileSubject.next(null);
    }
  }
}
