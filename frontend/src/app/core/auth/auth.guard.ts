import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

/** Opens the login popup. People stay on their page, and continue to the page they wanted after logging in. */
function askToLogIn(wanted: string): boolean | UrlTree {
  const router = inject(Router);
  inject(AuthService).login(wanted);
  // Opened from a link or bookmark: there is no page behind the popup yet
  return router.navigated ? false : router.parseUrl('/');
}

export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthService).isLoggedIn() || askToLogIn(state.url);

export const adminGuard: CanActivateFn = async (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isLoggedIn()) {
    return askToLogIn(state.url);
  }
  const profile = await firstValueFrom(authService.fetchProfile());
  return profile?.admin ? true : router.parseUrl('/');
};

/** There is no login page. Old links, and services such as Keycloak that come back here, get the popup. */
export const loginLink: CanActivateFn = (route) => {
  const authService = inject(AuthService);
  const answer = new URLSearchParams(route.fragment ?? '');
  const code = answer.get('code') ?? undefined;
  const failure = answer.get('error');
  const error = !failure ? undefined : failure === 'email'
    ? 'The email of this account is not confirmed yet. Please confirm it first, or use another account.'
    : 'The login was not completed. Please try again.';

  if (!authService.isLoggedIn()) {
    authService.login(code || failure ? authService.takeReturnUrl() : route.queryParamMap.get('returnUrl'), { code, error });
  }
  return inject(Router).parseUrl('/');
};
