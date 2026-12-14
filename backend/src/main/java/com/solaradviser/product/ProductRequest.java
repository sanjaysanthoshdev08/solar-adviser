package com.solaradviser.product;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Admin: add or change a product. */
public record ProductRequest(
        @NotNull(message = "Please choose a product type")
        ProductCategory category,

        @NotBlank(message = "Please type a product name")
        @Size(min = 3, max = 120, message = "Name must be 3 to 120 characters")
        String name,

        @Size(max = 500, message = "Description must be 500 characters or less")
        String description,

        @Min(value = 1, message = "VA must be at least 1") @Max(value = 1_000_000, message = "VA looks too big")
        Integer va,

        @DecimalMin(value = "0.1", message = "kW must be at least 0.1") @DecimalMax(value = "10000", message = "kW looks too big")
        Double kw,

        @DecimalMin(value = "1", message = "Volts must be at least 1") @DecimalMax(value = "1500", message = "Volts look too high")
        Double systemVolts,

        @Min(value = 1, message = "Ah must be at least 1") @Max(value = 10000, message = "Ah looks too big")
        Integer batteryAh,

        @DecimalMin(value = "0.1", message = "kWh must be at least 0.1") @DecimalMax(value = "10000", message = "kWh looks too big")
        Double batteryKwh,

        @Min(value = 1, message = "Panel watts must be at least 1") @Max(value = 2000, message = "Panel watts look too big")
        Integer panelWatts,

        @Size(max = 60, message = "Warranty must be 60 characters or less")
        String warranty,

        @Min(value = 0, message = "Price cannot be negative") @Max(value = 100_000_000, message = "Price looks too big")
        Integer price,

        Boolean active) {
}
