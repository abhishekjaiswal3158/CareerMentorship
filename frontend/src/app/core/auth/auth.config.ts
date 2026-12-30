import {
  BrowserCacheLocation,
  Configuration,
  LogLevel,
  PublicClientApplication,
  IPublicClientApplication,
  InteractionType
} from '@azure/msal-browser';
import { MsalGuardConfiguration } from '@azure/msal-angular';
import { environment } from '../../../environments/environment';
import { AuthRuntimeConfig } from '../models/user.model';

export interface ResolvedMsalSettings {
  configured: boolean;
  clientId: string;
  authority: string;
  redirectUri: string;
  postLogoutRedirectUri: string;
  apiScope: string;
}

const INERT_CLIENT_ID = '00000000-0000-0000-0000-000000000000';

let runtimeSettings: ResolvedMsalSettings = buildSettings(
  environment.msal?.clientId,
  environment.msal?.authority,
  environment.msal?.apiScope
);

function buildSettings(clientIdRaw?: string, authorityRaw?: string, apiScopeRaw?: string): ResolvedMsalSettings {
  const clientId = (clientIdRaw ?? '').trim();
  const authority = (authorityRaw ?? '').trim();
  const explicitScope = (apiScopeRaw ?? '').trim();
  const apiScope = explicitScope || (clientId ? `api://${clientId}/access_as_user` : '');
  const redirectUri = environment.msal?.redirectUri || (typeof window !== 'undefined' ? window.location.origin : '/');
  const postLogoutRedirectUri =
    environment.msal?.postLogoutRedirectUri || (typeof window !== 'undefined' ? window.location.origin : '/');

  return {
    configured: clientId.length > 0 && authority.length > 0,
    clientId,
    authority,
    redirectUri,
    postLogoutRedirectUri,
    apiScope
  };
}

export function getResolvedMsalSettings(): ResolvedMsalSettings {
  return runtimeSettings;
}

export async function loadRuntimeMsalSettings(): Promise<ResolvedMsalSettings> {
  try {
    const base = environment.apiUrl ? environment.apiUrl.replace(/\/$/, '') : '';
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 1800);
    const res = await fetch(`${base}/api/v1/auth/config`, { signal: controller.signal });
    clearTimeout(timer);

    if (res.ok) {
      const payload = await res.json();
      const data: AuthRuntimeConfig | undefined = payload?.data ?? payload;
      if (data?.entraConfigured && data.clientId && data.authority) {
        runtimeSettings = buildSettings(data.clientId, data.authority, data.apiScope);
      } else if (data?.localEnabled && !data.entraConfigured) {
        // The server would refuse Microsoft sign-ins, so use its email and password login
        runtimeSettings = buildSettings();
      }
    }
  } catch {
    // Fallback to build-time environment.msal when backend is offline
  }

  return runtimeSettings;
}

export function createMsalConfiguration(): Configuration {
  const settings = getResolvedMsalSettings();
  return {
    auth: {
      clientId: settings.configured ? settings.clientId : INERT_CLIENT_ID,
      authority: settings.configured
        ? settings.authority
        : 'https://login.microsoftonline.com/common',
      redirectUri: settings.redirectUri,
      postLogoutRedirectUri: settings.postLogoutRedirectUri
    },
    cache: {
      cacheLocation: BrowserCacheLocation.LocalStorage,
      storeAuthStateInCookie: false
    },
    system: {
      loggerOptions: {
        loggerCallback: (_level: LogLevel, message: string) => {
          if (!environment.production) {
            // Avoid verbose PII logging
          }
          void message;
        },
        logLevel: LogLevel.Error,
        piiLoggingEnabled: false
      }
    }
  };
}

export function MSALInstanceFactory(): IPublicClientApplication {
  return new PublicClientApplication(createMsalConfiguration());
}

export function MSALGuardConfigFactory(): MsalGuardConfiguration {
  const settings = getResolvedMsalSettings();
  const scopes = settings.apiScope ? ['openid', 'profile', 'email', settings.apiScope] : ['openid', 'profile', 'email'];
  return {
    interactionType: InteractionType.Redirect,
    authRequest: { scopes }
  };
}
