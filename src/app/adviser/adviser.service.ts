import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Product } from '../products/products.service';

export interface Appliance {
  key: string;
  name: string;
  watts: number;
  duty: number;
  motor: boolean;
}

export interface AdviserOptions {
  districts: string[];
  appliances: Appliance[];
  /** Whether the server can read photos of bills (OCR language data installed). */
  ocrAvailable: boolean;
  maxFiles: number;
}

export interface BillFields {
  units?: number;
  days?: number;
  amount?: number;
  periodFrom?: string;
  periodTo?: string;
  connectedLoadKw?: number;
  phase?: number;
  tariff?: string;
}

export interface BillReading {
  fileName: string;
  status: 'read' | 'partly' | 'failed';
  method?: 'pdf-text' | 'pdf-ocr' | 'photo-ocr';
  fields: BillFields;
  found: string[];
  message: string;
}

export interface AdviceRequest {
  bills: { units: number; days: number | null; amount: number | null }[];
  connectedLoadKw: number | null;
  phase: number | null;
  district: string;
  powerCutHours: number;
  noGrid: boolean;
  hasRoof: boolean;
  roofAreaSqft: number | null;
  goal: 'backup' | 'save' | 'both';
  appliances: { key: string; count: number }[];
}

export interface Solar {
  kw: number;
  panels: number;
  panelWatts: number;
  roofAreaSqft: number;
  monthlyUnits: number;
  coveragePercent: number;
  monthlySavings?: number;
}

export interface Backup {
  loadWatts: number;
  startWatts: number;
  hours: number;
  backupWh: number;
  inverterVa: number;
  systemVolts: number;
  leadAcidBatteries: number;
  leadAcidAh: number;
  lithiumKwh: number;
}

export interface Recommendation {
  type: 'ON_GRID' | 'HYBRID' | 'OFF_GRID' | 'INVERTER_UPS' | 'NONE';
  title: string;
  summary: string;
  reasons: string[];
  solar?: Solar;
  backup?: Backup;
  subsidy?: { amount: number; note: string };
  /** Catalog products that fit this option. */
  products?: MatchedProduct[];
  /** Sum of the main products, only when all of them have a price. */
  productsTotal?: number;
}

export interface MatchedProduct {
  role: string;
  product: Product;
  quantity: number;
  /** A choice instead of a main item (e.g. lithium instead of tubular); not in the total. */
  option: boolean;
  lineTotal?: number;
}

export interface AdviceResponse {
  usage: {
    dailyUnits: number;
    monthlyUnits: number;
    highestMonthlyUnits: number;
    costPerUnit?: number;
    monthlyBill?: number;
    district: string;
    sunHours: number;
    sunHoursWorstMonth: number;
    sunSource: string;
  };
  main: Recommendation;
  alternatives: Recommendation[];
  notes: string[];
}

/** Solar Adviser backend calls. Bills are read on the server and are not saved. */
@Injectable({ providedIn: 'root' })
export class AdviserService {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/v1/adviser';

  options(): Promise<AdviserOptions> {
    return firstValueFrom(this.http.get<AdviserOptions>(`${this.base}/options`));
  }

  readBills(files: File[]): Promise<BillReading[]> {
    const form = new FormData();
    files.forEach(f => form.append('files', f, f.name));
    return firstValueFrom(this.http.post<BillReading[]>(`${this.base}/bills`, form));
  }

  advice(request: AdviceRequest): Promise<AdviceResponse> {
    return firstValueFrom(this.http.post<AdviceResponse>(`${this.base}/advice`, request));
  }
}
