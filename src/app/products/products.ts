import { Component, OnInit, computed, inject, output, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../auth.service';
import {
  CATEGORIES,
  CATEGORY_ICON,
  Product,
  ProductCategory,
  ProductsService,
  categoryLabel,
  productSpecs,
} from './products.service';

/** Products page: every visible product, filtered by type. */
@Component({
  selector: 'app-products',
  imports: [CommonModule],
  templateUrl: './products.html',
  styleUrl: './products.scss',
})
export class Products implements OnInit {
  private readonly service = inject(ProductsService);

  /** "Ask for price" / "Get advice" buttons: the parent opens the Contact or Solar Adviser page. */
  readonly askPrice = output<string>();
  readonly openAdviser = output<void>();

  readonly products = signal<Product[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly filter = signal<ProductCategory | 'ALL'>('ALL');

  /** Only the types that have products, so there are no empty tabs. */
  readonly categories = computed(() => CATEGORIES.filter(c => this.products().some(p => p.category === c.key)));
  readonly shown = computed(() => {
    const f = this.filter();
    return f === 'ALL' ? this.products() : this.products().filter(p => p.category === f);
  });

  readonly icon = CATEGORY_ICON;
  readonly label = categoryLabel;
  readonly specs = productSpecs;

  async ngOnInit() {
    await this.load();
  }

  async load() {
    this.loading.set(true);
    this.error.set(null);
    try {
      this.products.set(await this.service.list());
    } catch (err) {
      this.error.set(AuthService.messageFor(err));
    } finally {
      this.loading.set(false);
    }
  }

  ask(p: Product) {
    this.askPrice.emit(`I am interested in: ${p.name}${p.price ? ` (₹${p.price.toLocaleString('en-IN')})` : ''}.\n`
      + 'Please send me the price and availability.');
  }
}
