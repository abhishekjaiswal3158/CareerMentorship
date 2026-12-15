import { Routes } from '@angular/router';
import { HomeComponent } from './features/home/home.component';
import { ProgramDetailPageComponent } from './features/programs/program-detail-page/program-detail-page.component';
import { ResumeReportComponent } from './features/resumes/resume-report/resume-report.component';

export const routes: Routes = [
  {
    path: '',
    component: HomeComponent,
    title: 'TechCounsel - IT Career Mentorship Platform'
  },
  {
    path: 'programs/:id',
    component: ProgramDetailPageComponent,
    title: 'Program Details - TechCounsel'
  },
  {
    path: 'assessments/:id',
    component: ResumeReportComponent,
    title: 'Resume Assessment Report - TechCounsel'
  },
  {
    path: '**',
    redirectTo: ''
  }
];
