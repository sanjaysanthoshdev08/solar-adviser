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

    /** type: ON_GRID, HYBRID, OFF_GRID, INVERTER_UPS or NONE. Parts that do not apply are null. */
    public record Recommendation(
            String type,
            String title,
            String summary,
            List<String> reasons,
            Solar solar,
            Backup backup,
            Subsidy subsidy) {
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
