import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

/** Open to everyone, so these never need the visitor's token. */
const PUBLIC = /\/api\/v1\/(programs|mentors|premium-services|chatbot|privacy|auth\/(config|google|session))(\/|\?|$)/;

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const apiBase = `${environment.apiUrl.replace(/\/$/, '')}/api/v1/`;

  if (!req.url.startsWith(apiBase) || PUBLIC.test(req.url) || !authService.isLoggedIn()) {
    return next(req);
  }

  const token = authService.getAccessToken();
  return next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req).pipe(
    catchError((err) => {
      // A late answer about an old session must not end a newer one
      if (err instanceof HttpErrorResponse && err.status === 401 && token === authService.getAccessToken()) {
        authService.endExpiredSession();
      }
      return throwError(() => err);
    })
  );
};
