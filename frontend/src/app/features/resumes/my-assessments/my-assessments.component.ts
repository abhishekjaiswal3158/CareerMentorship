import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { AssessmentHistoryItem, UserProfile } from '../../../core/models/user.model';

@Component({
  selector: 'app-my-assessments',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './my-assessments.component.html',
  styleUrl: './my-assessments.component.scss'
})
export class MyAssessmentsComponent implements OnInit {
  assessments: AssessmentHistoryItem[] = [];
  profile: UserProfile | null = null;
  isLoading = true;
  errorMessage = '';

  constructor(private authService: AuthService) {}

  ngOnInit(): void {
    this.authService.profile$.subscribe((p) => (this.profile = p));
    this.authService.getMyAssessments().subscribe({
      next: (list) => {
        this.assessments = list;
        this.isLoading = false;
      },
      error: () => {
        this.errorMessage = 'Could not load your saved assessments right now.';
        this.isLoading = false;
      }
    });
  }
}
