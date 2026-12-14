import { Injectable, PLATFORM_ID, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

export interface AuthUser {
  id: number;
  username: string;
  name: string;
  role: string;
  createdAt: string;
}

interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: AuthUser;
}

/**
 * Talks to the backend's /api/v1/auth endpoints.
 * The access token lives only in memory; the refresh token is an httpOnly cookie set by the backend,
 * so a page reload restores the session by calling /refresh.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly base = '/api/v1/auth';

  readonly user = signal<AuthUser | null>(null);
  private accessToken: string | null = null;

  /** The current access token (null when signed out), for calls that link data to the account. */
  token(): string | null {
    return this.accessToken;
  }

  /** rememberMe: stay signed in after the browser closes (otherwise only until it closes). */
  async register(name: string, username: string, password: string, rememberMe: boolean): Promise<void> {
    this.accept(await firstValueFrom(
      this.http.post<AuthResponse>(`${this.base}/register`, { name, username, password, rememberMe })));
  }

  async login(username: string, password: string, rememberMe: boolean): Promise<void> {
    this.accept(await firstValueFrom(
      this.http.post<AuthResponse>(`${this.base}/login`, { username, password, rememberMe })));
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post(`${this.base}/logout`, {}));
    } finally {
      this.accessToken = null;
      this.user.set(null);
    }
  }

  /** On page load in the browser: if a refresh cookie exists, sign the user back in quietly. */
  async restoreSession(): Promise<void> {
    if (!this.isBrowser) {
      return;
    }
    try {
      this.accept(await firstValueFrom(this.http.post<AuthResponse>(`${this.base}/refresh`, {})));
    } catch {
      // No session, or the backend is not running: stay signed out.
    }
  }

  /** Turns a failed request into one short message to show the user. */
  static messageFor(err: unknown): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error;
      if (body?.fieldErrors?.length) {
        return body.fieldErrors[0].message;
      }
      if (body?.message) {
        return body.message;
      }
      if (err.status === 0 || err.status === 502 || err.status === 503 || err.status === 504) {
        return 'Cannot reach the server. Please try again in a moment.';
      }
    }
    return 'Something went wrong. Please try again.';
  }

  private accept(res: AuthResponse): void {
    this.accessToken = res.accessToken;
    this.user.set(res.user);
  }
}
