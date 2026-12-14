package com.solaradviser.product;

/** Product types. Add new ones here and in the products_category_check constraint (via a new Flyway migration). */
public enum ProductCategory {
    HOME_UPS("Home UPS / inverter"),
    TUBULAR_BATTERY("Tubular battery"),
    LITHIUM_BATTERY("Lithium battery"),
    SOLAR_PANEL("Solar panel"),
    ONGRID_INVERTER("On-grid solar inverter"),
    HYBRID_INVERTER("Hybrid solar inverter"),
    OFFGRID_INVERTER("Off-grid solar inverter (PCU)");

    private final String label;

    ProductCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
