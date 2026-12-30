import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../environments/environment';

/** Every backend address sits under /api/v1 and wraps its answer in { data }. */
@Injectable({ providedIn: 'root' })
export class PlatformService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/api/v1`;

  get<T>(path: string, params: Record<string, string | number | boolean> = {}): Observable<T> {
    return this.http.get<{ data: T }>(this.base + path, { params }).pipe(map(r => r.data));
  }

  send<T>(method: 'POST' | 'PUT' | 'PATCH' | 'DELETE', path: string, body: unknown = {},
          params: Record<string, string> = {}): Observable<T> {
    return this.http.request<{ data: T }>(method, this.base + path, { body, params }).pipe(map(r => r?.data));
  }

  download(path: string, params: Record<string, string | number | boolean>): Observable<Blob> {
    return this.http.get(this.base + path, { params, responseType: 'blob' });
  }
}

export function errorText(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'We could not reach the server. Please check your internet and try again.';
    }
    const fields = err.error?.data;
    if (fields && typeof fields === 'object') {
      const first = Object.values(fields).find(v => typeof v === 'string');
      if (first) {
        return first as string;
      }
    }
    if (typeof err.error?.message === 'string') {
      return err.error.message;
    }
  }
  return 'Something went wrong. Please try again.';
}

export function money(amount: number | undefined, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency, maximumFractionDigits: 0 }).format(amount ?? 0);
}

/** Lists are stored as JSON text or as one item for each line. */
export function toList(value?: string | null): string[] {
  if (!value) {
    return [];
  }
  try {
    const parsed = JSON.parse(value);
    if (Array.isArray(parsed)) {
      return parsed.map(String);
    }
  } catch {
    // Not JSON
  }
  return value.split('\n').map(v => v.trim()).filter(Boolean);
}

/** COUNSELLING_SCHEDULED becomes Counselling scheduled */
export function label(code?: string | null): string {
  const text = (code ?? '').toLowerCase().replace(/_/g, ' ');
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** Only addresses inside this website, so a crafted link cannot send people elsewhere after login. */
export function safeReturnUrl(url: string | null | undefined): string {
  return url && /^\/(?![\/\\])/.test(url) && !url.startsWith('/login') ? url : '/dashboard';
}
