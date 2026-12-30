import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Order } from '../../core/models/platform.model';
import { PlatformService, errorText, money } from '../../core/services/platform.service';

/** The result of an order. In test mode it also stands in for the payment company's page. */
@Component({
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="page">
      <div class="container page-slim">
        @if (error) { <p class="notice bad" role="alert">{{ error }}</p> }
        @if (!order && !error) { <p>Loading your order</p> }
        @if (order; as o) {
          @if (testPage && o.status === 'PENDING') {
            <div class="page-head"><h1>Test payment</h1></div>
            <p class="notice info"><strong>No real money is taken.</strong> This page stands in for the payment company until one is connected.</p>
            <div class="panel stack">
              <div class="row row-between"><strong>{{ o.title }}</strong><strong>{{ amount }}</strong></div>
              <button type="button" class="btn btn-primary btn-block" [disabled]="busy" (click)="finish('PAID')">Pay successfully</button>
              <button type="button" class="btn btn-outline btn-block" [disabled]="busy" (click)="finish('FAILED')">Make the payment fail</button>
              <button type="button" class="btn btn-outline btn-block" [disabled]="busy" (click)="finish('CANCELLED')">Cancel</button>
            </div>
          } @else {
            <div class="panel stack" role="status">
              @switch (o.status) {
                @case ('PAID') {
                  <h1>Payment received</h1>
                  <p>{{ o.title }} is now open in your dashboard.</p>
                  <a routerLink="/dashboard" class="btn btn-primary btn-block">Go to my dashboard</a>
                }
                @case ('PENDING') {
                  <h1>Waiting for payment</h1>
                  <p>We have not received a confirmation yet. Your order stays open.</p>
                  @if (o.checkoutUrl) { <a [routerLink]="o.checkoutUrl" class="btn btn-primary btn-block">Continue payment</a> }
                }
                @default {
                  <h1>{{ o.status === 'FAILED' ? 'The payment did not go through' : 'You cancelled the payment' }}</h1>
                  <p>Nothing was unlocked. You can try again whenever you like.</p>
                  @if (o.programId) {
                    <a [routerLink]="['/checkout', o.programId]" class="btn btn-primary btn-block">Try again</a>
                    <a routerLink="/counselling" [queryParams]="{ program: o.programId }" class="btn btn-outline btn-block">Ask for help</a>
                  } @else {
                    <a routerLink="/dashboard" class="btn btn-primary btn-block">Back to my dashboard</a>
                  }
                }
              }
              <p class="muted">Order {{ o.ref.slice(0, 8) }}, {{ amount }}@if (o.provider === 'TEST') { (test, no real money)}</p>
            </div>
          }
        }
      </div>
    </div>
  `
})
export class OrderComponent implements OnInit {
  private readonly api = inject(PlatformService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute).snapshot;
  readonly testPage: boolean = !!this.route.data['test'];
  order?: Order;
  busy = false;
  error = '';

  get amount(): string { return money((this.order?.amountMinor ?? 0) / 100, this.order?.currency); }

  ngOnInit(): void {
    this.api.get<Order>(`/orders/${this.route.paramMap.get('ref')}/status`).subscribe({
      next: o => (this.order = o),
      error: err => (this.error = errorText(err))
    });
  }

  async finish(outcome: string): Promise<void> {
    this.busy = true;
    try {
      const o = await firstValueFrom(this.api.send<Order>('POST', `/payments/test/${this.order!.ref}`, {}, { outcome }));
      await this.router.navigate(['/orders', o.ref], { replaceUrl: true });
    } catch (err) {
      this.error = errorText(err);
    }
    this.busy = false;
  }
}
