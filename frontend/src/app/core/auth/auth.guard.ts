import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

/** Sends visitors to log in first, then back to the page they wanted. */
export const authGuard: CanActivateFn = async (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  await authService.initialize();

  if (authService.isLoggedIn()) {
    return true;
  }
  if (!authService.isConfigured()) {
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }
  authService.login(state.url);
  return false;
};

export const adminGuard: CanActivateFn = async (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  await authService.initialize();
  if (!authService.isLoggedIn()) {
    if (!authService.isConfigured()) {
      return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }
    authService.login(state.url);
    return false;
  }
  const profile = await firstValueFrom(authService.fetchProfile());
  return profile?.admin ? true : router.parseUrl('/');
};
