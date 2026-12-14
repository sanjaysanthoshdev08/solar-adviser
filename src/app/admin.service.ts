import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Observable, firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

export interface ContactMessage {
  id: number;
  name: string;
  phone?: string;
  email?: string;
  message: string;
  /** Set when the sender was signed in. */
  username?: string;
  createdAt: string;
  handledAt?: string;
}

export type MessageStatus = 'open' | 'handled' | 'all';

/** Admin page: reads and manages Contact page messages. The backend allows this only for ADMIN accounts. */
@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = '/api/v1/admin/contact-messages';

  list(status: MessageStatus): Promise<ContactMessage[]> {
    return this.call(headers => this.http.get<ContactMessage[]>(this.url, { params: { status }, headers }));
  }

  setHandled(id: number, handled: boolean): Promise<ContactMessage> {
    return this.call(headers => this.http.patch<ContactMessage>(`${this.url}/${id}`, { handled }, { headers }));
  }

  delete(id: number): Promise<unknown> {
    return this.call(headers => this.http.delete(`${this.url}/${id}`, { headers }));
  }

  /** The sign-in token lasts 15 minutes: on 401 get a fresh one from the session cookie and try once more. */
  private async call<T>(request: (headers: HttpHeaders) => Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request(this.headers()));
    } catch (err) {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        await this.auth.restoreSession();
        if (this.auth.token()) {
          return firstValueFrom(request(this.headers()));
        }
      }
      throw err;
    }
  }

  private headers(): HttpHeaders {
    return new HttpHeaders({ Authorization: `Bearer ${this.auth.token() ?? ''}` });
  }
}
