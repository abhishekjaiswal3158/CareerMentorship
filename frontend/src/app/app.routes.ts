import { Routes } from '@angular/router';
import { HomeComponent } from './features/home/home.component';
import { adminGuard, authGuard } from './core/auth/auth.guard';

const t = (name: string) => `${name} - TechCounsel`;

export const routes: Routes = [
  { path: '', component: HomeComponent, title: 'TechCounsel - IT Career Mentorship Platform' },
  { path: 'programs/:id', title: t('Program Details'),
    loadComponent: () => import('./features/programs/program-detail-page/program-detail-page.component').then(m => m.ProgramDetailPageComponent) },
  { path: 'assessments/:token', title: t('Resume Report'),
    loadComponent: () => import('./features/resumes/resume-report/resume-report.component').then(m => m.ResumeReportComponent) },
  { path: 'my-assessments', canActivate: [authGuard], title: t('My Resume Reports'),
    loadComponent: () => import('./features/resumes/my-assessments/my-assessments.component').then(m => m.MyAssessmentsComponent) },

  { path: 'login', title: t('Log In'), loadComponent: () => import('./features/auth/login.component').then(m => m.LoginComponent) },
  { path: 'counselling', title: t('Request Counselling'), loadComponent: () => import('./features/info/counselling.component').then(m => m.CounsellingComponent) },
  { path: 'mentors', title: t('Mentors'), loadComponent: () => import('./features/info/mentors.component').then(m => m.MentorsComponent) },
  { path: 'guides', title: t('Career Guides'), loadComponent: () => import('./features/info/guides.component').then(m => m.GuidesComponent) },
  { path: 'guides/:slug', title: t('Career Guides'), loadComponent: () => import('./features/info/guides.component').then(m => m.GuidesComponent) },
  { path: 'privacy', title: t('Privacy Notice'), data: { page: 'privacy' }, loadComponent: () => import('./features/info/legal.component').then(m => m.LegalComponent) },
  { path: 'terms', title: t('Terms'), data: { page: 'terms' }, loadComponent: () => import('./features/info/legal.component').then(m => m.LegalComponent) },
  { path: 'data-request', title: t('Data Request'), loadComponent: () => import('./features/info/data-request.component').then(m => m.DataRequestComponent) },

  { path: 'checkout/premium/:enrollmentId/:code', canActivate: [authGuard], title: t('Checkout'),
    loadComponent: () => import('./features/checkout/checkout.component').then(m => m.CheckoutComponent) },
  { path: 'checkout/:programId', canActivate: [authGuard], title: t('Checkout'),
    loadComponent: () => import('./features/checkout/checkout.component').then(m => m.CheckoutComponent) },
  { path: 'payment/test/:ref', canActivate: [authGuard], title: t('Test Payment'), data: { test: true },
    loadComponent: () => import('./features/checkout/order.component').then(m => m.OrderComponent) },
  { path: 'orders/:ref', canActivate: [authGuard], title: t('Your Order'),
    loadComponent: () => import('./features/checkout/order.component').then(m => m.OrderComponent) },

  { path: 'dashboard', canActivate: [authGuard], title: t('My Dashboard'),
    loadComponent: () => import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent) },
  { path: 'mentor', canActivate: [authGuard], title: t('My Students'),
    loadComponent: () => import('./features/dashboard/mentor.component').then(m => m.MentorComponent) },

  {
    path: 'admin', canActivate: [adminGuard], title: t('Admin'),
    loadComponent: () => import('./features/admin/admin-shell.component').then(m => m.AdminShellComponent),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'leads' },
      { path: 'leads', loadComponent: () => import('./features/admin/admin-leads.component').then(m => m.AdminLeadsComponent) },
      { path: 'enrollments', loadComponent: () => import('./features/admin/admin-enrollments.component').then(m => m.AdminEnrollmentsComponent) },
      { path: 'programs', loadComponent: () => import('./features/admin/admin-programs.component').then(m => m.AdminProgramsComponent) },
      { path: 'services', loadComponent: () => import('./features/admin/admin-services.component').then(m => m.AdminServicesComponent) },
      { path: 'mentors', loadComponent: () => import('./features/admin/admin-mentors.component').then(m => m.AdminMentorsComponent) },
      { path: 'reports', loadComponent: () => import('./features/admin/admin-reports.component').then(m => m.AdminReportsComponent) },
      { path: 'privacy', loadComponent: () => import('./features/admin/admin-privacy.component').then(m => m.AdminPrivacyComponent) }
    ]
  },
  { path: '**', redirectTo: '' }
];
