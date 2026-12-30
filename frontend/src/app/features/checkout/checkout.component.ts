import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Dashboard, Order, Premium } from '../../core/models/platform.model';
import { Program } from '../../core/models/program.model';
import { PlatformService, errorText, money, toList } from '../../core/services/platform.service';

/** Checkout for a program, or for a premium service that belongs to one of the student's programs. */
@Component({
  standalone: true,
  imports: [FormsModule, RouterLink],
  template: `
    <div class="page">
      <div class="container page-narrow">
        <div class="page-head"><h1>Checkout</h1></div>
        @if (loading) { <p>Loading your order</p> }
        @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
        @if (item; as it) {
          <div class="panel stack">
            <div class="row row-between">
              <h2>{{ it.title }}</h2>
              <strong class="price">{{ price }}</strong>
            </div>
            @if (program) { <p class="muted">{{ program.durationInWeeks }} weeks. One-time fee.</p> }
            @if (premium) {
              <p class="muted">{{ premium.accessDays ? 'Access for ' + premium.accessDays + ' days.' : 'One-time fee.' }} Added to {{ programTitle }}.</p>
              <p>{{ premium.description }}</p>
            }
            @if (deliverables.length) {
              <h3>What you get</h3>
              <ul class="ticks">@for (d of deliverables; track d) { <li>{{ d }}</li> }</ul>
            }
            @if (program?.refundTerms) {
              <h3>Refund terms</h3>
              <p>{{ program?.refundTerms }}</p>
            }
          </div>
          <form class="panel stack" (ngSubmit)="pay()">
            <label class="check">
              <input type="checkbox" name="terms" [(ngModel)]="accepted">
              <span>I have read what is included and I accept the <a class="text-link" routerLink="/terms" target="_blank">terms</a>. I understand that a job is not guaranteed.</span>
            </label>
            <button type="submit" class="btn btn-primary btn-lg btn-block" [disabled]="busy">{{ busy ? 'Please wait' : 'Continue to payment' }}</button>
            @if (program) {
              <p class="muted">Not sure yet? <a class="text-link" routerLink="/counselling" [queryParams]="{ program: program.id, source: 'PROGRAM_PAGE' }">Talk to a counsellor first</a>.</p>
            }
          </form>
        }
      </div>
    </div>
  `,
  styles: [`
    .price { font-size: 1.5rem; color: var(--color-heading); }
    .ticks li { padding: 0.45rem 0; border-bottom: 1px solid var(--color-border); }
    .ticks li:last-child { border-bottom: 0; }
  `]
})
export class CheckoutComponent implements OnInit {
  private readonly api = inject(PlatformService);
  private readonly router = inject(Router);
  private readonly params = inject(ActivatedRoute).snapshot.paramMap;

  program?: Program;
  premium?: Premium;
  programTitle = '';
  loading = true;
  busy = false;
  accepted = false;
  error = '';

  get item(): { title: string } | undefined { return this.program ?? this.premium; }
  get price(): string {
    const it = this.program ?? this.premium;
    return money(it?.price, it?.currency);
  }
  get deliverables(): string[] { return toList(this.program?.deliverables); }

  async ngOnInit(): Promise<void> {
    try {
      const programId = this.params.get('programId');
      if (programId) {
        this.program = await firstValueFrom(this.api.get<Program>(`/programs/${Number(programId)}`));
      } else {
        const dash = await firstValueFrom(this.api.get<Dashboard>('/student/dashboard'));
        const enrollment = dash.enrollments.find(e => e.id === Number(this.params.get('enrollmentId')));
        this.premium = enrollment?.premium.find(p => p.code === this.params.get('code'));
        this.programTitle = enrollment?.programTitle ?? '';
        if (!this.premium) {
          this.error = 'This service is not available right now.';
        }
      }
    } catch (err) {
      this.error = errorText(err);
    }
    this.loading = false;
  }

  async pay(): Promise<void> {
    if (!this.accepted) {
      this.error = 'Please tick the box to accept the terms first.';
      window.scrollTo(0, 0);
      return;
    }
    this.busy = true;
    this.error = '';
    try {
      const order = await firstValueFrom(this.program
        ? this.api.send<Order>('POST', '/orders', { programId: this.program.id, termsAccepted: true })
        : this.api.send<Order>('POST', '/premium-purchases', {
            enrollmentId: Number(this.params.get('enrollmentId')), serviceCode: this.premium!.code, termsAccepted: true
          }));
      if (order.checkoutUrl?.startsWith('/')) {
        await this.router.navigateByUrl(order.checkoutUrl);
      } else if (order.checkoutUrl) {
        window.location.assign(order.checkoutUrl);
      }
    } catch (err) {
      this.error = errorText(err);
      window.scrollTo(0, 0);
    }
    this.busy = false;
  }
}
