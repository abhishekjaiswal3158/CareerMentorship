import { Injectable, NgZone } from '@angular/core';

/** The small part of Google's own library that we use. */
interface GoogleId {
  initialize(options: {
    client_id: string; nonce: string; cancel_on_tap_outside: boolean; callback: (reply: { credential: string }) => void;
  }): void;
  renderButton(place: HTMLElement, options: Record<string, string | number>): void;
  prompt(): void;
  cancel(): void;
}

export interface GoogleAnswer {
  credential: string;
  verifier: string;
}

const SCRIPT = 'https://accounts.google.com/gsi/client';

/** Google's official button and its small box at the top right. Google tells us who the person is. */
@Injectable({
  providedIn: 'root'
})
export class GoogleSignInService {
  private ready: Promise<GoogleId> | null = null;
  private onAnswer: (answer: GoogleAnswer) => void = () => {};

  constructor(private zone: NgZone) {}

  /** Gets every answer, from the box and from the button. */
  listen(onAnswer: (answer: GoogleAnswer) => void): void {
    this.onAnswer = onAnswer;
  }

  /** Asks Google to show its box. Google decides if and where: we cannot force or move it. */
  async showBox(clientId: string, stillWanted: () => boolean): Promise<void> {
    const google = await this.load(clientId);
    if (stillWanted()) {
      google.prompt();
    }
  }

  async hideBox(): Promise<void> {
    (await this.ready?.catch(() => null))?.cancel();
  }

  async showButton(place: HTMLElement, clientId: string): Promise<void> {
    const google = await this.load(clientId);
    google.renderButton(place, {
      type: 'standard', theme: 'outline', size: 'large', text: 'signin_with', shape: 'rectangular',
      logo_alignment: 'center', width: Math.min(400, Math.max(200, Math.floor(place.clientWidth)))
    });
  }

  private load(clientId: string): Promise<GoogleId> {
    this.ready ??= this.start(clientId).catch((err) => {
      // Lets the next try load it again
      this.ready = null;
      throw err;
    });
    return this.ready;
  }

  /** Google's library must be set up only once for each page load. */
  private async start(clientId: string): Promise<GoogleId> {
    await this.loadScript();
    const verifier = base64Url(crypto.getRandomValues(new Uint8Array(32)));
    // Google signs this hash into its answer, so the answer works only together with the value kept here
    const hash = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
    const google = (window as any).google.accounts.id as GoogleId;
    google.initialize({
      client_id: clientId,
      nonce: base64Url(new Uint8Array(hash)),
      // A click on our page must not close the box: Google would then hide it for hours
      cancel_on_tap_outside: false,
      callback: ({ credential }) => this.zone.run(() => this.onAnswer({ credential, verifier }))
    });
    return google;
  }

  private loadScript(): Promise<void> {
    return new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = SCRIPT;
      script.async = true;
      script.onload = () => resolve();
      script.onerror = () => {
        script.remove();
        reject(new Error('Google did not load'));
      };
      document.head.appendChild(script);
    });
  }
}

export function base64Url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
