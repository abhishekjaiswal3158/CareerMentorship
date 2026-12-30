import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { PlatformService, errorText } from '../../core/services/platform.service';
import { FooterComponent } from '../../shared/components/footer/footer.component';

@Component({
  standalone: true,
  imports: [FormsModule, FooterComponent],
  template: `
    <div class="page">
      <div class="container page-slim">
        <div class="page-head"><h1>Data request</h1><p>Ask us to delete your data or send you a copy. We will check that the email is yours first.</p></div>
        @if (sent) {
          <p class="notice good" role="status">We have your request and will reply to {{ email }}.</p>
        } @else {
          <form class="panel stack" (ngSubmit)="submit()">
            @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
            <div class="field">
              <label for="type">What do you need?</label>
              <select id="type" name="type" [(ngModel)]="type">
                <option value="DELETE">Delete my data</option>
                <option value="COPY">Send me a copy of my data</option>
              </select>
            </div>
            <div class="field">
              <label for="email">Email you used with us</label>
              <input id="email" name="email" type="email" autocomplete="email" [(ngModel)]="email" maxlength="200" required>
            </div>
            <div class="field">
              <label for="details">Details (optional)</label>
              <textarea id="details" name="details" rows="3" [(ngModel)]="details" maxlength="2000"></textarea>
            </div>
            <button type="submit" class="btn btn-primary btn-block" [disabled]="busy">{{ busy ? 'Sending' : 'Send request' }}</button>
          </form>
        }
      </div>
    </div>
    <app-footer></app-footer>
  `
})
export class DataRequestComponent {
  private readonly api = inject(PlatformService);
  type = 'DELETE';
  email = inject(AuthService).getActiveAccount()?.username ?? '';
  details = '';
  busy = false;
  sent = false;
  error = '';

  async submit(): Promise<void> {
    if (!this.email.trim()) {
      this.error = 'Please enter your email.';
      return;
    }
    this.busy = true;
    this.error = '';
    try {
      await firstValueFrom(this.api.send('POST', '/privacy/requests', { type: this.type, email: this.email, details: this.details }));
      this.sent = true;
    } catch (err) {
      this.error = errorText(err);
    }
    this.busy = false;
  }
}
