import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = async () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  await authService.initialize();

  if (authService.isLoggedIn()) {
    return true;
  }

  authService.login();
  if (!authService.isConfigured()) {
    return router.parseUrl('/');
  }
  return false;
};

export const adminGuard: CanActivateFn = async () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  await authService.initialize();

  if (!authService.isLoggedIn()) {
    authService.login();
    if (!authService.isConfigured()) {
      return router.parseUrl('/');
    }
    return false;
  }

  const profile = await new Promise((resolve) => {
    authService.fetchProfile().subscribe((p) => resolve(p));
  });

  if ((profile as any)?.admin) {
    return true;
  }

  return router.parseUrl('/');
};
