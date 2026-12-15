import { Routes } from '@angular/router';
import { HomeComponent } from './features/home/home.component';
import { ProgramDetailPageComponent } from './features/programs/program-detail-page/program-detail-page.component';
import { ResumeReportComponent } from './features/resumes/resume-report/resume-report.component';
import { MyAssessmentsComponent } from './features/resumes/my-assessments/my-assessments.component';
import { AdminProgramsComponent } from './features/admin/admin-programs/admin-programs.component';
import { adminGuard, authGuard } from './core/auth/auth.guard';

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
    path: 'my-assessments',
    component: MyAssessmentsComponent,
    canActivate: [authGuard],
    title: 'My Assessments - TechCounsel'
  },
  {
    path: 'admin/programs',
    component: AdminProgramsComponent,
    canActivate: [adminGuard],
    title: 'Manage Programs - TechCounsel Admin'
  },
  {
    path: '**',
    redirectTo: ''
  }
];
