import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { PlatformService, errorText } from '../../core/services/platform.service';

interface ServiceForm { code: string; title: string; description: string; content: string; price: number; accessDays: number | null; published: boolean; }

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    @if (saved) { <p class="notice good" role="status">Saved.</p> }
    @for (s of services; track s.code) {
      <form class="panel" (ngSubmit)="save(s)">
        <h2>{{ s.title }}</h2>
        <p class="notice info">Keep this service about practice and preparation. Hidden help during an employer's interview or test is not allowed.</p>
        <div class="form-grid">
          <div class="field wide"><label [for]="'t' + s.code">Title</label><input [id]="'t' + s.code" name="t" [(ngModel)]="s.title" maxlength="200"></div>
          <div class="field"><label [for]="'p' + s.code">Price (₹)</label><input [id]="'p' + s.code" name="p" type="number" min="1" [(ngModel)]="s.price"></div>
          <div class="field"><label [for]="'a' + s.code">Access in days</label><input [id]="'a' + s.code" name="a" type="number" min="1" [(ngModel)]="s.accessDays"><small>Leave empty for no end date</small></div>
          <div class="field wide"><label [for]="'d' + s.code">Description everyone sees</label><textarea [id]="'d' + s.code" name="d" rows="3" [(ngModel)]="s.description" maxlength="4000"></textarea></div>
          <div class="field wide"><label [for]="'c' + s.code">What buyers see after payment</label><textarea [id]="'c' + s.code" name="c" rows="4" [(ngModel)]="s.content" maxlength="8000"></textarea></div>
          <label class="check wide"><input type="checkbox" name="pub" [(ngModel)]="s.published"> Offer this to enrolled students</label>
        </div>
        <button type="submit" class="btn btn-primary" style="margin-top: 1.25rem">Save</button>
      </form>
    }
  `
})
export class AdminServicesComponent implements OnInit {
  private readonly api = inject(PlatformService);
  services: ServiceForm[] = [];
  error = '';
  saved = false;

  ngOnInit(): void {
    this.api.get<{ service: ServiceForm; content: string }[]>('/admin/premium-services').subscribe({
      next: list => (this.services = list.map(x => ({ ...x.service, content: x.content }))),
      error: err => (this.error = errorText(err))
    });
  }

  async save(s: ServiceForm): Promise<void> {
    this.error = '';
    this.saved = false;
    try {
      await firstValueFrom(this.api.send('PUT', `/admin/premium-services/${s.code}`, s));
      this.saved = true;
    } catch (err) {
      this.error = errorText(err);
    }
    window.scrollTo(0, 0);
  }
}
