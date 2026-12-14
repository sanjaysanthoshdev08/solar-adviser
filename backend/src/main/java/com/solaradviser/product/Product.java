package com.solaradviser.product;

/**
 * One product. Only the spec fields that fit its category are set; the rest are null.
 * price: selling price in rupees, or null for "Ask for price".
 */
public record Product(
        long id,
        ProductCategory category,
        String name,
        String description,
        Integer va,
        Double kw,
        Double systemVolts,
        Integer batteryAh,
        Double batteryKwh,
        Integer panelWatts,
        String warranty,
        Integer price,
        boolean active) {
}
