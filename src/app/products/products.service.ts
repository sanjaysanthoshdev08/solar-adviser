import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Observable, firstValueFrom } from 'rxjs';
import { AuthService } from '../auth.service';

export type ProductCategory =
  | 'HOME_UPS'
  | 'TUBULAR_BATTERY'
  | 'LITHIUM_BATTERY'
  | 'SOLAR_PANEL'
  | 'ONGRID_INVERTER'
  | 'HYBRID_INVERTER'
  | 'OFFGRID_INVERTER';

export interface Product {
  id: number;
  category: ProductCategory;
  name: string;
  description?: string;
  va?: number;
  kw?: number;
  systemVolts?: number;
  batteryAh?: number;
  batteryKwh?: number;
  panelWatts?: number;
  warranty?: string;
  /** Rupees; empty = "Ask for price". */
  price?: number;
  active: boolean;
}

/** What the Admin page sends to add or change a product. */
export type ProductInput = Omit<Product, 'id'>;

export interface CategoryOption {
  key: ProductCategory;
  label: string;
}

/** Product type names, in the same order as the backend. */
export const CATEGORIES: CategoryOption[] = [
  { key: 'HOME_UPS', label: 'Home UPS / inverter' },
  { key: 'TUBULAR_BATTERY', label: 'Tubular battery' },
  { key: 'LITHIUM_BATTERY', label: 'Lithium battery' },
  { key: 'SOLAR_PANEL', label: 'Solar panel' },
  { key: 'ONGRID_INVERTER', label: 'On-grid solar inverter' },
  { key: 'HYBRID_INVERTER', label: 'Hybrid solar inverter' },
  { key: 'OFFGRID_INVERTER', label: 'Off-grid solar inverter (PCU)' },
];

export const CATEGORY_ICON: Record<ProductCategory, string> = {
  HOME_UPS: 'power',
  TUBULAR_BATTERY: 'battery_full',
  LITHIUM_BATTERY: 'battery_charging_full',
  SOLAR_PANEL: 'solar_power',
  ONGRID_INVERTER: 'electrical_services',
  HYBRID_INVERTER: 'battery_charging_full',
  OFFGRID_INVERTER: 'wb_sunny',
};

export function categoryLabel(key: ProductCategory): string {
  return CATEGORIES.find(c => c.key === key)?.label ?? key;
}

/** Short spec line, e.g. "1500 VA · 24 V" or "12 V · 150 Ah". */
export function productSpecs(p: Product): string {
  const parts: string[] = [];
  if (p.va) parts.push(`${p.va} VA`);
  if (p.kw) parts.push(`${p.kw} kW`);
  if (p.panelWatts) parts.push(`${p.panelWatts} W`);
  if (p.systemVolts) parts.push(`${p.systemVolts} V`);
  if (p.batteryAh) parts.push(`${p.batteryAh} Ah`);
  if (p.batteryKwh) parts.push(`${p.batteryKwh} kWh`);
  return parts.join(' · ');
}

/** Products page (everyone) and product editing on the Admin page (ADMIN accounts only). */
@Injectable({ providedIn: 'root' })
export class ProductsService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly adminUrl = '/api/v1/admin/products';

  list(): Promise<Product[]> {
    return firstValueFrom(this.http.get<Product[]>('/api/v1/products'));
  }

  adminList(): Promise<Product[]> {
    return this.call(headers => this.http.get<Product[]>(this.adminUrl, { headers }));
  }

  create(p: ProductInput): Promise<Product> {
    return this.call(headers => this.http.post<Product>(this.adminUrl, p, { headers }));
  }

  update(id: number, p: ProductInput): Promise<Product> {
    return this.call(headers => this.http.put<Product>(`${this.adminUrl}/${id}`, p, { headers }));
  }

  delete(id: number): Promise<unknown> {
    return this.call(headers => this.http.delete(`${this.adminUrl}/${id}`, { headers }));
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
