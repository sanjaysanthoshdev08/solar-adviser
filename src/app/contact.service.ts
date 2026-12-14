import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthService } from './auth.service';

export interface ContactForm {
  name: string;
  phone: string;
  email: string;
  message: string;
}

/** Sends Contact page messages to the backend, which stores them in the database. */
@Injectable({ providedIn: 'root' })
export class ContactService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = '/api/v1/contact';

  async send(form: ContactForm): Promise<void> {
    const token = this.auth.token();
    try {
      await this.post(form, token);
    } catch (err) {
      // An expired sign-in token must not block the message: send it again without the account link.
      if (token && err instanceof HttpErrorResponse && err.status === 401) {
        await this.post(form, null);
        return;
      }
      throw err;
    }
  }

  private post(form: ContactForm, token: string | null) {
    const headers = token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : undefined;
    return firstValueFrom(this.http.post(this.url, form, { headers }));
  }
}
