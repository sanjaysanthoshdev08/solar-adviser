package com.solaradviser.adviser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.solaradviser.adviser.AdviceResponse.Backup;
import com.solaradviser.adviser.AdviceResponse.MatchedProduct;
import com.solaradviser.adviser.AdviceResponse.Recommendation;
import com.solaradviser.adviser.AdviceResponse.Solar;
import com.solaradviser.product.Product;
import com.solaradviser.product.ProductCategory;

class ProductMatcherTest {

    private final ProductMatcher matcher = new ProductMatcher(null);

    private static Product ups(long id, int va, double volts, Integer price) {
        return new Product(id, ProductCategory.HOME_UPS, "UPS " + va, null, va, null, volts, null, null, null, null, price, true);
    }

    private static Product tubular(long id, int ah, Integer price) {
        return new Product(id, ProductCategory.TUBULAR_BATTERY, "Battery " + ah, null, null, null, 12.0, ah, null, null, null, price, true);
    }

    private static Product lithium(long id, double volts, double kwh) {
        return new Product(id, ProductCategory.LITHIUM_BATTERY, "Li " + volts, null, null, null, volts, 100, kwh, null, null, null, true);
    }

    private static Product panel(long id, int watts, Integer price) {
        return new Product(id, ProductCategory.SOLAR_PANEL, "Panel " + watts, null, null, null, null, null, null, watts, null, price, true);
    }

    private static Product ongrid(long id, double kw) {
        return new Product(id, ProductCategory.ONGRID_INVERTER, "On-grid " + kw, null, null, kw, null, null, null, null, null, null, true);
    }

    private final List<Product> catalog = List.of(
            ups(1, 900, 12, 6000), ups(2, 1500, 24, 9000), ups(3, 2500, 24, 14000),
            tubular(4, 100, 11000), tubular(5, 150, 15000), tubular(6, 200, 19000),
            lithium(7, 12.8, 1.28), lithium(8, 25.6, 2.56), lithium(9, 51.2, 5.12),
            panel(10, 440, null), panel(11, 550, 14000),
            ongrid(12, 2), ongrid(13, 3));

    @Test
    void upsGetsSmallestBigEnoughInverterAndBatteriesForItsVoltage() {
        Backup backup = new Backup(600, 1200, 2, 1200, 1500, 24, 2, 150, 2.0);
        Recommendation r = matcher.match(new Recommendation("INVERTER_UPS", "t", "s", List.of(), null, backup, null), catalog);

        List<MatchedProduct> p = r.products();
        assertEquals("UPS 1500", p.get(0).product().name());
        assertEquals("Battery 150", p.get(1).product().name());
        assertEquals(2, p.get(1).quantity()); // 24 V bank = 2 batteries
        assertEquals("Li 25.6", p.get(2).product().name());
        assertTrue(p.get(2).option());
        assertEquals(1, p.get(2).quantity());
        assertEquals(9000 + 2 * 15000, r.productsTotal()); // lithium option not counted
    }

    @Test
    void onGridGetsInverterAndPanelsAndNoTotalWhenAPriceIsMissing() {
        Solar solar = new Solar(2.5, 5, 550, 250, 300, 100, null);
        Recommendation r = matcher.match(new Recommendation("ON_GRID", "t", "s", List.of(), solar, null, null), catalog);

        assertEquals("On-grid 3.0", r.products().get(0).product().name());
        assertEquals("Panel 550", r.products().get(1).product().name());
        assertEquals(5, r.products().get(1).quantity());
        assertNull(r.productsTotal()); // the inverter has no price
    }

    @Test
    void tooBigForTheCatalogLeavesTheInverterOut() {
        Backup backup = new Backup(3000, 6000, 2, 6000, 7500, 48, 8, 150, 9.0);
        Recommendation r = matcher.match(new Recommendation("INVERTER_UPS", "t", "s", List.of(), null, backup, null), catalog);

        assertTrue(r.products().stream().noneMatch(m -> m.product().category() == ProductCategory.HOME_UPS));
        assertEquals(8, r.products().get(0).quantity()); // 48 V bank, 8 x 150 Ah
    }

    @Test
    void noneHasNoProducts() {
        Recommendation r = matcher.match(new Recommendation("NONE", "t", "s", List.of(), null, null, null), catalog);
        assertNull(r.products());
    }
}
