import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const apiBase = environment.apiUrl ? `${environment.apiUrl.replace(/\/$/, '')}/api/v1/` : '/api/v1/';

  if (!req.url.includes('/api/v1/') || (!req.url.startsWith(apiBase) && !req.url.startsWith('/api/v1/'))) {
    return next(req);
  }

  const isStrictlyProtected =
    req.url.includes('/api/v1/auth/me')
    || req.url.includes('/api/v1/auth/my-assessments')
    || req.url.includes('/api/v1/admin/');

  const isOptionalAuth = req.method === 'POST' && req.url.endsWith('/api/v1/resume-assessments');

  if (!isStrictlyProtected && !(isOptionalAuth && authService.isLoggedIn())) {
    return next(req);
  }

  return from(authService.getAccessToken(false)).pipe(
    switchMap((token) => {
      if (!token) {
        return next(req);
      }
      const authorizedReq = req.clone({
        setHeaders: {
          Authorization: `Bearer ${token}`
        }
      });
      return next(authorizedReq);
    })
  );
};
