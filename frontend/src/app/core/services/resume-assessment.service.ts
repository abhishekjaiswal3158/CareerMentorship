import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import { AiStatus, ResumeAssessment } from '../models/resume-assessment.model';

@Injectable({
  providedIn: 'root'
})
export class ResumeAssessmentService {
  private readonly apiUrl = `${environment.apiUrl}/api/v1/resume-assessments`;

  constructor(private http: HttpClient) {}

  getAiStatus(): Observable<AiStatus> {
    return this.http.get<any>(`${this.apiUrl}/ai-status`).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }

  submitAssessment(file: File, targetRole: string, jobDescription?: string): Observable<ResumeAssessment> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('targetRole', targetRole);
    if (jobDescription && jobDescription.trim()) {
      formData.append('jobDescription', jobDescription.trim());
    }

    return this.http.post<any>(this.apiUrl, formData).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }

  getAssessmentById(id: number): Observable<ResumeAssessment> {
    return this.http.get<any>(`${this.apiUrl}/${id}`).pipe(
      map(res => (res && res.data) ? res.data : res)
    );
  }
}
