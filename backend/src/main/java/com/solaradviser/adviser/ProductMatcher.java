package com.solaradviser.adviser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import org.springframework.stereotype.Component;

import com.solaradviser.adviser.AdviceResponse.Backup;
import com.solaradviser.adviser.AdviceResponse.MatchedProduct;
import com.solaradviser.adviser.AdviceResponse.Recommendation;
import com.solaradviser.adviser.AdviceResponse.Solar;
import com.solaradviser.product.Product;
import com.solaradviser.product.ProductCategory;
import com.solaradviser.product.ProductRepository;

/**
 * Picks catalog products that fit each recommendation: the smallest inverter that is big enough,
 * panels, and batteries (tubular, with lithium as an option). Only visible (active) products are used.
 */
@Component
public class ProductMatcher {

    private final ProductRepository products;

    public ProductMatcher(ProductRepository products) {
        this.products = products;
    }

    public AdviceResponse attach(AdviceResponse advice) {
        List<Product> all = products.list(true, null);
        List<Recommendation> alternatives = advice.alternatives().stream().map(r -> match(r, all)).toList();
        return new AdviceResponse(advice.usage(), match(advice.main(), all), alternatives, advice.notes());
    }

    Recommendation match(Recommendation r, List<Product> all) {
        List<MatchedProduct> matched = new ArrayList<>();
        Solar solar = r.solar();
        Backup backup = r.backup();
        Product inverter = switch (r.type()) {
            case "INVERTER_UPS" -> smallestAtLeast(all, ProductCategory.HOME_UPS, p -> num(p.va()), backup.inverterVa());
            case "HYBRID" -> smallestAtLeast(all, ProductCategory.HYBRID_INVERTER, p -> num(p.kw()), solar.kw());
            case "ON_GRID" -> smallestAtLeast(all, ProductCategory.ONGRID_INVERTER, p -> num(p.kw()), solar.kw());
            case "OFF_GRID" -> smallestAtLeast(all, ProductCategory.OFFGRID_INVERTER, p -> num(p.va()),
                    backup.inverterVa());
            default -> null;
        };
        if (inverter != null) {
            matched.add(line(r.type().equals("INVERTER_UPS") ? "Inverter / UPS" : "Solar inverter", inverter, 1, false));
        }

        if (solar != null) {
            panel(all).ifPresent(p -> matched.add(line("Solar panels", p,
                    (int) Math.ceil(solar.kw() * 1000 / p.panelWatts()), false)));
        }

        if (backup != null && backup.backupWh() > 0) {
            // The battery bank must match the chosen inverter's voltage when the catalog says what it is.
            double bankVolts = inverter != null && inverter.systemVolts() != null
                    ? inverter.systemVolts() : backup.systemVolts();
            tubular(all).ifPresent(p -> matched.add(line("Batteries", p,
                    AdviceService.leadAcidCount(backup.backupWh(), bankVolts, p.batteryAh()), false)));
            lithium(all, bankVolts).ifPresent(p -> matched.add(line("Or lithium batteries", p,
                    (int) Math.max(1, Math.ceil(backup.lithiumKwh() / p.batteryKwh() - 1e-9)), true)));
        }

        if (matched.isEmpty()) {
            return r;
        }
        List<MatchedProduct> main = matched.stream().filter(m -> !m.option()).toList();
        Integer total = main.stream().allMatch(m -> m.lineTotal() != null)
                ? main.stream().mapToInt(MatchedProduct::lineTotal).sum() : null;
        return r.withProducts(matched, total);
    }

    private static Product smallestAtLeast(List<Product> all, ProductCategory category, ToDoubleFunction<Product> size,
                                           double needed) {
        return all.stream()
                .filter(p -> p.category() == category && size.applyAsDouble(p) >= needed - 1e-9)
                .min(Comparator.comparingDouble(size).thenComparing(Product::id))
                .orElse(null);
    }

    /** The panel size the advice is worked out with (550 W), or else the biggest panel. */
    private static Optional<Product> panel(List<Product> all) {
        List<Product> panels = all.stream()
                .filter(p -> p.category() == ProductCategory.SOLAR_PANEL && p.panelWatts() != null && p.panelWatts() > 0)
                .toList();
        return panels.stream().filter(p -> p.panelWatts() == AdviceService.PANEL_WATTS).findFirst()
                .or(() -> panels.stream().max(Comparator.comparingInt(Product::panelWatts)));
    }

    /** The battery size the advice is worked out with (150 Ah), or else the nearest size. */
    private static Optional<Product> tubular(List<Product> all) {
        return all.stream()
                .filter(p -> p.category() == ProductCategory.TUBULAR_BATTERY && p.batteryAh() != null && p.batteryAh() > 0)
                .min(Comparator.comparingInt((Product p) -> Math.abs(p.batteryAh() - AdviceService.BATTERY_AH))
                        .thenComparing(Product::id));
    }

    /** A lithium pack for this bank voltage: 12.8 V for 12 V, 25.6 V for 24 V, 48 / 51.2 V for 48 V. */
    private static Optional<Product> lithium(List<Product> all, double bankVolts) {
        return all.stream()
                .filter(p -> p.category() == ProductCategory.LITHIUM_BATTERY && p.batteryKwh() != null
                        && p.batteryKwh() > 0 && p.systemVolts() != null
                        && p.systemVolts() >= bankVolts * 0.95 && p.systemVolts() <= bankVolts * 1.12)
                .max(Comparator.comparingDouble(Product::batteryKwh).thenComparing(Product::id));
    }

    private static MatchedProduct line(String role, Product p, int quantity, boolean option) {
        Integer lineTotal = p.price() == null ? null : p.price() * quantity;
        return new MatchedProduct(role, p, quantity, option, lineTotal);
    }

    private static double num(Number n) {
        return n == null ? -1 : n.doubleValue();
    }
}
