import { Component, OnInit, PLATFORM_ID, inject, output, signal } from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../auth.service';
import {
  AdviceRequest, AdviceResponse, AdviserOptions, AdviserService, BillReading, Recommendation,
} from './adviser.service';

/** One bill row on the "Check your numbers" step. */
interface BillRow {
  label: string;
  units: number | null;
  days: number | null;
  amount: number | null;
  reading?: BillReading;
}

type Step = 'upload' | 'check' | 'questions' | 'advice';

/**
 * Solar Adviser: upload KSEB bills -> check the numbers -> a few questions -> advice.
 * Bills are read on our own server with free tools (PDF reader + OCR) and are not saved.
 */
@Component({
  selector: 'app-adviser',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './adviser.html',
  styleUrl: './adviser.scss',
})
export class Adviser implements OnInit {
  private readonly api = inject(AdviserService);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  /** "Talk to an adviser": the parent opens the Contact page with this text in the message. */
  readonly talkToAdviser = output<string>();

  readonly steps: { key: Step; label: string }[] = [
    { key: 'upload', label: 'Your bills' },
    { key: 'check', label: 'Check numbers' },
    { key: 'questions', label: 'Your home' },
    { key: 'advice', label: 'Advice' },
  ];

  step = signal<Step>('upload');
  options = signal<AdviserOptions | null>(null);
  busy = signal<boolean>(false);
  error = signal<string | null>(null);
  dragging = signal<boolean>(false);

  // Step 1: files
  files = signal<File[]>([]);

  // Step 2: numbers (plain fields for ngModel)
  billRows: BillRow[] = [];
  connectedLoadKw: number | null = null;
  phase: number | null = null;

  // Step 3: questions
  district = '';
  powerCutHours: number | null = 2;
  noGrid = false;
  hasRoof: boolean | null = true;
  roofAreaSqft: number | null = null;
  goal: 'backup' | 'save' | 'both' = 'both';
  counts: Partial<Record<string, number>> = { 'led-bulb': 4, fan: 2, tv: 1, wifi: 1, fridge: 1 };

  // Step 4
  advice = signal<AdviceResponse | null>(null);

  async ngOnInit() {
    if (!this.isBrowser) {
      return;
    }
    try {
      this.options.set(await this.api.options());
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    }
  }

  stepIndex(key: Step): number {
    return this.steps.findIndex(s => s.key === key);
  }

  // ---------------------------------------------------------------- step 1: upload

  onFilesChosen(event: Event) {
    const input = event.target as HTMLInputElement;
    this.addFiles(Array.from(input.files ?? []));
    input.value = ''; // allow choosing the same file again
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    this.dragging.set(false);
    this.addFiles(Array.from(event.dataTransfer?.files ?? []));
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    this.dragging.set(true);
  }

  private addFiles(chosen: File[]) {
    this.error.set(null);
    const max = this.options()?.maxFiles ?? 6;
    const ok = chosen.filter(f => /\.(pdf|jpe?g|png)$/i.test(f.name) || /^(application\/pdf|image\/(jpeg|png))$/.test(f.type));
    if (ok.length < chosen.length) {
      this.error.set('Only PDF, JPG and PNG files can be read.');
    }
    const tooBig = ok.filter(f => f.size > 10 * 1024 * 1024);
    if (tooBig.length) {
      this.error.set('Each file must be 10 MB or smaller.');
    }
    const next = [...this.files(), ...ok.filter(f => f.size <= 10 * 1024 * 1024)];
    if (next.length > max) {
      this.error.set(`You can upload up to ${max} bills.`);
    }
    this.files.set(next.slice(0, max));
  }

  removeFile(index: number) {
    this.files.update(list => list.filter((_, i) => i !== index));
  }

  async readBills() {
    if (!this.files().length || this.busy()) {
      return;
    }
    this.error.set(null);
    this.busy.set(true);
    try {
      const readings = await this.api.readBills(this.files());
      this.billRows = readings.map((r, i) => ({
        label: `Bill ${i + 1}`,
        units: r.fields.units ?? null,
        days: r.fields.days ?? null,
        amount: r.fields.amount ?? null,
        reading: r,
      }));
      this.connectedLoadKw = readings.map(r => r.fields.connectedLoadKw).find(v => v != null) ?? null;
      this.phase = readings.map(r => r.fields.phase).find(v => v != null) ?? null;
      this.goTo('check');
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.busy.set(false);
    }
  }

  typeInstead() {
    this.error.set(null);
    this.billRows = [this.blankRow(1)];
    this.goTo('check');
  }

  // ---------------------------------------------------------------- step 2: check

  addRow() {
    this.billRows.push(this.blankRow(this.billRows.length + 1));
  }

  removeRow(index: number) {
    this.billRows.splice(index, 1);
    this.billRows.forEach((r, i) => (r.label = `Bill ${i + 1}`));
  }

  private blankRow(n: number): BillRow {
    return { label: `Bill ${n}`, units: null, days: 60, amount: null };
  }

  toQuestions() {
    this.error.set(null);
    if (!this.billRows.length) {
      this.error.set('Please add at least one bill.');
      return;
    }
    const missing = this.billRows.findIndex(r => !r.units || r.units < 1);
    if (missing >= 0) {
      this.error.set(`Please type the units used for ${this.billRows[missing].label}. You find it on the bill as "Units consumed".`);
      return;
    }
    const badDays = this.billRows.find(r => r.days != null && (r.days < 7 || r.days > 120));
    if (badDays) {
      this.error.set(`Bill days for ${badDays.label} must be between 7 and 120.`);
      return;
    }
    this.goTo('questions');
  }

  // ---------------------------------------------------------------- step 3: questions

  changeCount(key: string, delta: number) {
    this.counts[key] = Math.max(0, Math.min(50, (this.counts[key] ?? 0) + delta));
  }

  backupWatts(): number {
    return (this.options()?.appliances ?? []).reduce((sum, a) => sum + a.watts * (this.counts[a.key] ?? 0), 0);
  }

  async getAdvice() {
    this.error.set(null);
    if (!this.district) {
      this.error.set('Please choose your district.');
      return;
    }
    if (this.powerCutHours == null || this.powerCutHours < 0 || this.powerCutHours > 24) {
      this.error.set('Please type the hours of power cuts per day (0 to 24).');
      return;
    }
    if (this.hasRoof == null) {
      this.error.set('Please tell us if you have roof space for solar panels.');
      return;
    }
    const request: AdviceRequest = {
      bills: this.billRows.map(r => ({ units: r.units!, days: r.days, amount: r.amount })),
      connectedLoadKw: this.connectedLoadKw || null,
      phase: this.phase,
      district: this.district,
      powerCutHours: this.noGrid ? 24 : this.powerCutHours,
      noGrid: this.noGrid,
      hasRoof: this.hasRoof,
      roofAreaSqft: this.hasRoof ? this.roofAreaSqft || null : null,
      goal: this.goal,
      appliances: Object.entries(this.counts)
        .filter((entry): entry is [string, number] => (entry[1] ?? 0) > 0)
        .map(([key, count]) => ({ key, count })),
    };
    this.busy.set(true);
    try {
      this.advice.set(await this.api.advice(request));
      this.goTo('advice');
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.busy.set(false);
    }
  }

  // ---------------------------------------------------------------- step 4: advice

  icon(type: Recommendation['type']): string {
    return {
      ON_GRID: 'solar_power',
      HYBRID: 'battery_charging_full',
      OFF_GRID: 'wb_sunny',
      INVERTER_UPS: 'battery_full',
      NONE: 'eco',
    }[type];
  }

  contactAboutAdvice() {
    const a = this.advice();
    if (!a) {
      return;
    }
    const lines = [
      `I used the Solar Adviser. Suggested: ${a.main.title}.`,
      `My use: about ${a.usage.monthlyUnits} units a month (${a.usage.district}).`,
      'Please contact me with a quote.',
    ];
    this.talkToAdviser.emit(lines.join('\n'));
  }

  /** "Ask for a quote for these": Contact page with the matching products listed. */
  askQuote(r: Recommendation) {
    const a = this.advice();
    const lines = [`I used the Solar Adviser. Please send me a quote for: ${r.title}.`];
    for (const m of (r.products ?? []).filter(x => !x.option)) {
      lines.push(`- ${m.quantity} × ${m.product.name}`);
    }
    if (a) {
      lines.push(`My use: about ${a.usage.monthlyUnits} units a month (${a.usage.district}).`);
    }
    this.talkToAdviser.emit(lines.join('\n'));
  }

  startOver() {
    this.files.set([]);
    this.billRows = [];
    this.connectedLoadKw = null;
    this.phase = null;
    this.advice.set(null);
    this.error.set(null);
    this.goTo('upload');
  }

  goTo(step: Step) {
    this.error.set(null);
    this.step.set(step);
    if (this.isBrowser) {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }
}
