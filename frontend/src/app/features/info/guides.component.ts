import { Component, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FooterComponent } from '../../shared/components/footer/footer.component';
import { GUIDES, Guide } from './guides';

/** Shows the list, or one guide when the address has its name. */
@Component({
  standalone: true,
  imports: [RouterLink, FooterComponent],
  template: `
    <div class="page">
      @if (guide; as g) {
        <article class="container page-narrow prose">
          <p class="muted"><a class="text-link" routerLink="/guides">All career guides</a></p>
          <div class="page-head"><h1>{{ g.title }}</h1><p>{{ g.summary }}</p></div>
          @for (s of g.sections; track s.heading) {
            <h2>{{ s.heading }}</h2>
            @if (s.text) { <p>{{ s.text }}</p> }
            @if (s.list) { <ul>@for (item of s.list; track item) { <li>{{ item }}</li> }</ul> }
          }
          <div class="panel stack" style="margin-top: 2.5rem">
            <h2 style="margin-top: 0">See where your resume stands</h2>
            <p>Get a score and a list of what to fix first. It is free and needs no account.</p>
            <a routerLink="/" fragment="resume-checker" class="btn btn-primary">Check my resume</a>
          </div>
        </article>
      } @else {
        <div class="container">
          <div class="page-head"><h1>Career guides</h1><p>Short, practical advice for each stage of an IT career.</p></div>
          <ul class="guides">
            @for (g of guides; track g.slug) {
              <li><a [routerLink]="['/guides', g.slug]"><h2>{{ g.title }}</h2><p>{{ g.summary }}</p></a></li>
            }
          </ul>
        </div>
      }
    </div>
    <app-footer></app-footer>
  `,
  styles: [`
    .guides { border-top: 1px solid var(--color-border); max-width: 52rem; }
    .guides a { display: block; padding: 1.5rem 0; border-bottom: 1px solid var(--color-border); }
    .guides a:hover h2 { color: var(--color-primary); text-decoration: underline; text-underline-offset: 4px; }
    .guides p { margin-top: 0.35rem; }
  `]
})
export class GuidesComponent {
  readonly guides = GUIDES;
  guide?: Guide;

  constructor() {
    const title = inject(Title);
    const slug = inject(ActivatedRoute).snapshot.paramMap.get('slug');
    this.guide = GUIDES.find(g => g.slug === slug);
    if (this.guide) {
      title.setTitle(`${this.guide.title} - TechCounsel`);
    }
  }
}
