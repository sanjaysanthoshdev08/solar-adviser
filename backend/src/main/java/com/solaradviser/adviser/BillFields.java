package com.solaradviser.adviser;

import java.time.LocalDate;

/**
 * The numbers read from one electricity bill. Any field can be null when it was not found;
 * the customer checks and fills them in on the website before advice is given.
 */
public record BillFields(
        Integer units,              // units (kWh) used in the bill period
        Integer days,               // length of the bill period in days
        Double amount,              // total amount of the bill, in rupees
        LocalDate periodFrom,
        LocalDate periodTo,
        Double connectedLoadKw,
        Integer phase,              // 1 or 3
        String tariff) {            // e.g. "LT-1A"
}
