import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { Program } from '../models/program.model';
import { environment } from '../../../environments/environment';

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

@Injectable({
  providedIn: 'root'
})
export class ProgramService {
  private readonly apiUrl = `${environment.apiUrl}/api/v1/programs`;
  private readonly adminApiUrl = `${environment.apiUrl}/api/v1/admin/programs`;

  constructor(private http: HttpClient) {}

  getAllPrograms(): Observable<Program[]> {
    return this.http.get<any>(this.apiUrl).pipe(
      map(res => (res && res.data) ? res.data : (Array.isArray(res) ? res : []))
    );
  }

  getProgramsByCategory(category: string): Observable<Program[]> {
    const params = new HttpParams().set('category', category);
    return this.http.get<any>(this.apiUrl, { params }).pipe(
      map(res => (res && res.data) ? res.data : (Array.isArray(res) ? res : []))
    );
  }

  getProgramById(id: number): Observable<Program> {
    return this.http.get<any>(`${this.apiUrl}/${id}`).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }

  getAllAdminPrograms(): Observable<Program[]> {
    return this.http.get<any>(this.adminApiUrl).pipe(
      map(res => (res && res.data) ? res.data : (Array.isArray(res) ? res : []))
    );
  }

  createProgram(payload: Partial<Program> & { published?: boolean }): Observable<Program> {
    return this.http.post<any>(this.adminApiUrl, payload).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }

  getAdminProgram(id: number): Observable<Program> {
    return this.http.get<any>(`${this.adminApiUrl}/${id}`).pipe(map(res => res.data));
  }

  updateProgram(id: number, payload: Partial<Program>): Observable<Program> {
    return this.http.put<any>(`${this.adminApiUrl}/${id}`, payload).pipe(map(res => res.data));
  }

  togglePublishStatus(id: number): Observable<void> {
    return this.http.patch<any>(`${this.adminApiUrl}/${id}/publish`, {}).pipe(
      map(() => void 0)
    );
  }

  deleteProgram(id: number): Observable<void> {
    return this.http.delete<any>(`${this.adminApiUrl}/${id}`).pipe(
      map(() => void 0)
    );
  }
}
