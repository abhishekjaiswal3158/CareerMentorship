import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FooterComponent } from '../../shared/components/footer/footer.component';

@Component({
  standalone: true,
  imports: [RouterLink, FooterComponent],
  template: `
    <div class="page">
      <article class="container page-narrow prose">
        @if (page === 'privacy') {
          <div class="page-head"><h1>Privacy notice</h1><p>What we collect, why, and how to have it removed.</p></div>
          <p class="notice info">Draft. A legal professional must check this page before the website opens to the public.</p>
          <h2>What we collect</h2>
          <ul>
            <li>Your resume file name, its text and the report we make from it</li>
            <li>Contact details and goals that you send in a form or in the chat</li>
            <li>Your name, email and account ID from Google or another sign-in service, if you log in with one. We never see that password</li>
            <li>Account details, orders and your progress if you join a program</li>
          </ul>
          <h2>Why we use it</h2>
          <p>To score your resume, reply to your request, run your program and keep payment records. We send tips and offers only if you tick that box yourself.</p>
          <h2>AI services</h2>
          <p>Your resume text, and what you type in the chat, is sent to an outside AI provider, currently Mistral AI, to prepare your report or answer. The score is guidance, not a hiring decision. Please remove ID numbers and other private details from your resume before you upload it.</p>
          <h2>Google login</h2>
          <p>While you are not logged in, our pages load Google's login box. Google can then see that your browser opened our website. Google handles this under its own privacy policy.</p>
          <h2>Who can see a report</h2>
          <p>If you were logged in, only you and our team can open it. If you were not, anyone who has the private link can open it, so share it with care. You can delete a report from its own page at any time.</p>
          <h2>How long we keep it</h2>
          <p>We keep reports until you delete them or ask us to. Order records may be kept longer where the law requires it.</p>
          <h2>Your choices</h2>
          <p>You can ask for a copy of your data or ask us to delete it. <a class="text-link" routerLink="/data-request">Send a data request</a>.</p>
        } @else {
          <div class="page-head"><h1>Terms</h1><p>The main points when you use the website or join a program.</p></div>
          <p class="notice info">Draft. A legal professional must check this page before the website opens to the public.</p>
          <h2>What we offer</h2>
          <p>Resume checks, counselling and mentorship programs. Each program page lists what is included, how long it lasts and the fee.</p>
          <h2>No job guarantee</h2>
          <p>We help you prepare. We do not promise a job, an interview or a salary, because those decisions belong to employers.</p>
          <h2>Payment and refunds</h2>
          <p>You see the full fee before you pay. The refund terms shown at checkout are saved with your order, so later changes do not affect you.</p>
          <h2>Fair interview practice</h2>
          <p>Our interview help is for practice and preparation. We do not give hidden help during an employer's interview or test.</p>
          <h2>Your part</h2>
          <p>Share true information, keep your login private and respect mentors' time.</p>
        }
      </article>
    </div>
    <app-footer></app-footer>
  `
})
export class LegalComponent {
  readonly page: string = inject(ActivatedRoute).snapshot.data['page'];
}
