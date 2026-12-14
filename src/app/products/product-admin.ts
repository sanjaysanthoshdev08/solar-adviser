import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../auth.service';
import {
  CATEGORIES,
  Product,
  ProductCategory,
  ProductInput,
  ProductsService,
  categoryLabel,
  productSpecs,
} from './products.service';

/** Which size fields each product type uses on the form. */
const FIELDS: Record<ProductCategory, (keyof ProductInput)[]> = {
  HOME_UPS: ['va', 'systemVolts'],
  TUBULAR_BATTERY: ['systemVolts', 'batteryAh'],
  LITHIUM_BATTERY: ['systemVolts', 'batteryAh', 'batteryKwh'],
  SOLAR_PANEL: ['panelWatts'],
  ONGRID_INVERTER: ['kw'],
  HYBRID_INVERTER: ['kw', 'systemVolts'],
  OFFGRID_INVERTER: ['va', 'systemVolts'],
};

const SIZE_FIELDS: (keyof ProductInput)[] = ['va', 'kw', 'systemVolts', 'batteryAh', 'batteryKwh', 'panelWatts'];

function emptyForm(category: ProductCategory = 'HOME_UPS'): ProductInput {
  return { category, name: '', description: '', warranty: '', active: true };
}

/** Admin page: add, change, hide and delete products. */
@Component({
  selector: 'app-product-admin',
  imports: [CommonModule, FormsModule],
  templateUrl: './product-admin.html',
  styleUrl: './product-admin.scss',
})
export class ProductAdmin implements OnInit {
  private readonly service = inject(ProductsService);

  readonly categories = CATEGORIES;
  readonly label = categoryLabel;
  readonly specs = productSpecs;

  readonly products = signal<Product[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly busy = signal(false);
  readonly filter = signal<ProductCategory | 'ALL'>('ALL');
  readonly shown = computed(() => {
    const f = this.filter();
    return f === 'ALL' ? this.products() : this.products().filter(p => p.category === f);
  });

  /** null = form closed; 0 = adding a new product; otherwise the id being changed. */
  readonly editingId = signal<number | null>(null);
  form: ProductInput = emptyForm();
  formError = signal<string | null>(null);

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    this.error.set(null);
    try {
      this.products.set(await this.service.adminList());
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.loading.set(false);
    }
  }

  uses(field: keyof ProductInput): boolean {
    return FIELDS[this.form.category].includes(field);
  }

  add() {
    const f = this.filter();
    this.form = emptyForm(f === 'ALL' ? 'HOME_UPS' : f);
    this.formError.set(null);
    this.editingId.set(0);
  }

  edit(p: Product) {
    const { id, ...rest } = p;
    this.form = { ...rest, description: p.description ?? '', warranty: p.warranty ?? '' };
    this.formError.set(null);
    this.editingId.set(id);
  }

  cancel() {
    this.editingId.set(null);
  }

  async save() {
    // Send only the size fields this type uses; empty boxes become "not set".
    const body: ProductInput = { ...this.form };
    for (const key of SIZE_FIELDS) {
      const v = body[key] as unknown;
      if (!this.uses(key) || v === '' || v === null || v === undefined) {
        delete body[key];
      }
    }
    if ((body.price as unknown) === '' || body.price === null) {
      delete body.price;
    }
    this.busy.set(true);
    this.formError.set(null);
    try {
      const id = this.editingId();
      const saved = id ? await this.service.update(id, body) : await this.service.create(body);
      this.products.update(list => (id ? list.map(p => (p.id === id ? saved : p)) : [...list, saved]));
      this.editingId.set(null);
    } catch (err) {
      this.formError.set(AuthService.messageFor(err));
    } finally {
      this.busy.set(false);
    }
  }

  async toggleActive(p: Product) {
    const { id, ...rest } = p;
    this.busy.set(true);
    this.error.set(null);
    try {
      const saved = await this.service.update(id, { ...rest, active: !p.active });
      this.products.update(list => list.map(x => (x.id === id ? saved : x)));
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.busy.set(false);
    }
  }

  async remove(p: Product) {
    if (!confirm(`Delete "${p.name}" for good? To take it off the site for a while, use Hide instead.`)) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.service.delete(p.id);
      this.products.update(list => list.filter(x => x.id !== p.id));
      if (this.editingId() === p.id) {
        this.editingId.set(null);
      }
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.busy.set(false);
    }
  }
}
