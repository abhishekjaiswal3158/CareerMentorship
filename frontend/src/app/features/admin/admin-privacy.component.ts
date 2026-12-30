import { DatePipe } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { PlatformService, errorText } from '../../core/services/platform.service';

interface PrivacyRequest { id: number; email: string; type: string; details?: string; status: string; handledBy?: string; createdAt: string; }

@Component({
  standalone: true,
  imports: [DatePipe],
  template: `
    @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
    <p class="notice info">Check that the email really belongs to the person before you send or delete anything. Marking a request as done does not delete data by itself.</p>
    <div class="table-wrap"><table class="table"><thead><tr><th>Date</th><th>Email</th><th>Request</th><th>Details</th><th>Status</th></tr></thead><tbody>
      @for (r of requests; track r.id) {
        <tr><td>{{ r.createdAt | date: 'd MMM y' }}</td><td>{{ r.email }}</td><td>{{ r.type === 'DELETE' ? 'Delete my data' : 'Send a copy' }}</td><td>{{ r.details }}</td>
          <td>@if (r.status === 'DONE') { <span class="tag good">Done</span> {{ r.handledBy }} } @else { <button type="button" class="btn btn-outline btn-sm" (click)="done(r)">Mark as done</button> }</td></tr>
      } @empty { <tr><td colspan="5">No requests.</td></tr> }
    </tbody></table></div>
  `
})
export class AdminPrivacyComponent implements OnInit {
  private readonly api = inject(PlatformService);
  requests: PrivacyRequest[] = [];
  error = '';

  ngOnInit(): void { this.load(); }

  done(r: PrivacyRequest): void {
    this.api.send('POST', `/admin/privacy-requests/${r.id}/done`).subscribe({ next: () => this.load(), error: err => (this.error = errorText(err)) });
  }

  private load(): void {
    this.api.get<PrivacyRequest[]>('/admin/privacy-requests').subscribe({ next: r => (this.requests = r), error: err => (this.error = errorText(err)) });
  }
}
