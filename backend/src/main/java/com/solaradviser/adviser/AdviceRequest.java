package com.solaradviser.adviser;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Everything the customer confirmed on the website: their bill numbers and their answers. */
public record AdviceRequest(
        @NotEmpty(message = "Please add at least one bill")
        @Size(max = 12, message = "Please add at most 12 bills")
        List<@Valid Bill> bills,

        @DecimalMin(value = "0.1", message = "Connected load looks too small")
        @DecimalMax(value = "100", message = "Connected load looks too big")
        Double connectedLoadKw,

        @Min(value = 1, message = "Phase must be 1 or 3") @Max(value = 3, message = "Phase must be 1 or 3")
        Integer phase,

        @NotBlank(message = "Please choose your district")
        String district,

        @NotNull(message = "Please tell us the hours of power cuts")
        @DecimalMin(value = "0", message = "Power cut hours cannot be negative")
        @DecimalMax(value = "24", message = "Power cut hours must be 24 or less")
        Double powerCutHours,

        Boolean noGrid,            // null = false

        @NotNull(message = "Please tell us if you have roof space")
        Boolean hasRoof,

        @Min(value = 0, message = "Roof area cannot be negative")
        @Max(value = 100000, message = "Roof area looks too big")
        Integer roofAreaSqft,

        @NotBlank(message = "Please choose what you want")
        @Pattern(regexp = "backup|save|both", message = "Please choose what you want")
        String goal,

        @Size(max = 30, message = "Too many appliances")
        List<@Valid ApplianceCount> appliances) {

    public record Bill(
            @NotNull(message = "Please type the units for every bill")
            @Min(value = 1, message = "Units must be at least 1")
            @Max(value = 20000, message = "Units look too high for a home bill")
            Integer units,

            @Min(value = 7, message = "Bill days must be at least 7")
            @Max(value = 120, message = "Bill days must be 120 or less")
            Integer days,

            @DecimalMin(value = "0", message = "Amount cannot be negative")
            @DecimalMax(value = "1000000", message = "Amount looks too high")
            Double amount) {
    }

    public record ApplianceCount(
            @NotBlank String key,
            @Min(value = 0, message = "Count cannot be negative") @Max(value = 50, message = "Count looks too high")
            @NotNull(message = "Count is required") Integer count) {
    }
}
