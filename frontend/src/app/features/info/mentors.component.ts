import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Mentor } from '../../core/models/platform.model';
import { PlatformService } from '../../core/services/platform.service';
import { FooterComponent } from '../../shared/components/footer/footer.component';

@Component({
  standalone: true,
  imports: [RouterLink, FooterComponent],
  template: `
    <div class="page">
      <div class="container">
        <div class="page-head">
          <h1>Our mentors</h1>
          <p>The people who review your work and run your mock interviews.</p>
        </div>
        @if (loading) {
          <p>Loading mentors</p>
        } @else if (failed) {
          <p class="notice bad" role="alert">We could not load the mentors. Please try again in a moment.</p>
        } @else if (mentors.length === 0) {
          <div class="panel stack">
            <h2>Mentor profiles are coming soon</h2>
            <p>Want to know who would work with you? Ask on a free counselling call and we will match you by role and experience.</p>
            <a routerLink="/counselling" class="btn btn-primary">Request counselling</a>
          </div>
        } @else {
          <ul class="mentors">
            @for (m of mentors; track m.id) {
              <li class="panel stack">
                <div class="row">
                  @if (m.photoUrl) {
                    <img [src]="m.photoUrl" [alt]="m.name" width="64" height="64" loading="lazy">
                  }
                  <div>
                    <h2>{{ m.name }}</h2>
                    <p class="muted">{{ m.jobTitle }}{{ m.company ? ', ' + m.company : '' }}</p>
                  </div>
                </div>
                @if (m.experienceYears) { <p class="muted">{{ m.experienceYears }} years of experience</p> }
                @if (m.expertise) { <p><strong>Helps with:</strong> {{ m.expertise }}</p> }
                @if (m.bio) { <p>{{ m.bio }}</p> }
                @if (m.linkedinUrl) {
                  <a class="text-link" [href]="m.linkedinUrl" target="_blank" rel="noopener noreferrer">LinkedIn profile of {{ m.name }}</a>
                }
              </li>
            }
          </ul>
        }
      </div>
    </div>
    <app-footer></app-footer>
  `,
  styles: [`
    .mentors { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 20rem), 1fr)); gap: 1.25rem; }
    img { width: 64px; height: 64px; border-radius: 50%; object-fit: cover; }
  `]
})
export class MentorsComponent implements OnInit {
  private readonly api = inject(PlatformService);
  mentors: Mentor[] = [];
  loading = true;
  failed = false;

  ngOnInit(): void {
    this.api.get<Mentor[]>('/mentors').subscribe({
      next: list => { this.mentors = list; this.loading = false; },
      error: () => { this.failed = true; this.loading = false; }
    });
  }
}
