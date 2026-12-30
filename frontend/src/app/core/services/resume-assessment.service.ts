import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map, tap } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { LatestResult, ResumeAssessment } from '../models/resume-assessment.model';

@Injectable({
  providedIn: 'root'
})
export class ResumeAssessmentService {
  private readonly apiUrl = `${environment.apiUrl}/api/v1/resume-assessments`;
  private readonly latestResultKey = 'techcounsel.latestResult';

  constructor(private http: HttpClient) {}

  submitAssessment(file: File, targetRole: string, jobDescription?: string): Observable<ResumeAssessment> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('targetRole', targetRole);
    if (jobDescription && jobDescription.trim()) {
      formData.append('jobDescription', jobDescription.trim());
    }

    return this.http.post<any>(this.apiUrl, formData).pipe(
      map(res => (res && res.data) ? res.data : res),
      tap(result => this.saveLatestResult(result))
    );
  }

  getAssessment(token: string): Observable<ResumeAssessment> {
    return this.http.get<any>(`${this.apiUrl}/${encodeURIComponent(token)}`).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }

  deleteAssessment(token: string): Observable<unknown> {
    return this.http.delete(`${this.apiUrl}/${encodeURIComponent(token)}`).pipe(
      tap(() => {
        if (this.getLatestResult()?.token === token) {
          sessionStorage.removeItem(this.latestResultKey);
        }
      })
    );
  }

  /** Kept only for this browser tab, so it is gone when the tab is closed. */
  getLatestResult(): LatestResult | null {
    try {
      const saved = sessionStorage.getItem(this.latestResultKey);
      const result: LatestResult | null = saved ? JSON.parse(saved) : null;
      return result?.token ? result : null;
    } catch {
      return null;
    }
  }

  private saveLatestResult(result: ResumeAssessment): void {
    if (!result?.token) {
      return;
    }
    const latest: LatestResult = {
      token: result.token,
      fileName: result.fileName,
      overallScore: result.overallScore,
      passing: result.passing,
      bars: (result.categoryScores ?? []).slice(0, 3).map(c => ({ name: c.categoryName, percentage: c.percentage })),
      recommendedTitle: result.recommendedProgram?.title
    };
    try {
      sessionStorage.setItem(this.latestResultKey, JSON.stringify(latest));
    } catch {
      // Storage can be blocked; the report still opens without the card
    }
  }
}
