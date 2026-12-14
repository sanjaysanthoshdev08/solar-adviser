package com.solaradviser.adviser;

import java.util.List;

/** The advice shown to the customer: their usage, the main recommendation, other options and the assumptions. */
public record AdviceResponse(Usage usage, Recommendation main, List<Recommendation> alternatives, List<String> notes) {

    public record Usage(
            double dailyUnits,
            int monthlyUnits,
            int highestMonthlyUnits,
            Double costPerUnit,       // from the bill amounts; null when no amounts were given
            Integer monthlyBill,
            String district,
            double sunHours,
            double sunHoursWorstMonth,
            String sunSource) {
    }

    /**
     * type: ON_GRID, HYBRID, OFF_GRID, INVERTER_UPS or NONE. Parts that do not apply are null.
     * products: catalog products that fit this recommendation (added by ProductMatcher).
     * productsTotal: sum of the main (not optional) products, only when all of them have a price.
     */
    public record Recommendation(
            String type,
            String title,
            String summary,
            List<String> reasons,
            Solar solar,
            Backup backup,
            Subsidy subsidy,
            List<MatchedProduct> products,
            Integer productsTotal) {

        public Recommendation(String type, String title, String summary, List<String> reasons, Solar solar,
                              Backup backup, Subsidy subsidy) {
            this(type, title, summary, reasons, solar, backup, subsidy, null, null);
        }

        public Recommendation withProducts(List<MatchedProduct> matched, Integer total) {
            return new Recommendation(type, title, summary, reasons, solar, backup, subsidy, matched, total);
        }
    }

    /**
     * role: what it is for, e.g. "Inverter", "Batteries", "Solar panels".
     * option: true for a choice instead of a main item (e.g. lithium instead of tubular); not counted in the total.
     * lineTotal: price x quantity, when the product has a price.
     */
    public record MatchedProduct(String role, com.solaradviser.product.Product product, int quantity, boolean option,
                                 Integer lineTotal) {
    }

    public record Solar(
            double kw,
            int panels,
            int panelWatts,
            int roofAreaSqft,
            int monthlyUnits,         // expected generation per month (average)
            int coveragePercent,      // share of your use it covers
            Integer monthlySavings) { // rupees per month, when the bill amount is known
    }

    public record Backup(
            int loadWatts,            // appliances running together
            int startWatts,           // short peak when a motor starts
            double hours,
            int backupWh,
            int inverterVa,
            int systemVolts,
            int leadAcidBatteries,    // count of 12 V batteries
            int leadAcidAh,
            double lithiumKwh) {
    }

    public record Subsidy(int amount, String note) {}
}
