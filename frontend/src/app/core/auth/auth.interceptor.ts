import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, throwError } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

/** Open to everyone, so these never need the visitor's token. */
const PUBLIC = /\/api\/v1\/(programs|mentors|premium-services|chatbot|privacy|auth\/(config|login|register))(\/|\?|$)/;

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const apiBase = `${environment.apiUrl.replace(/\/$/, '')}/api/v1/`;

  if (!req.url.startsWith(apiBase) || PUBLIC.test(req.url) || !authService.isLoggedIn()) {
    return next(req);
  }

  return from(authService.getAccessToken(false)).pipe(
    switchMap((token) => next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req)),
    catchError((err) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        authService.endExpiredSession();
      }
      return throwError(() => err);
    })
  );
};
