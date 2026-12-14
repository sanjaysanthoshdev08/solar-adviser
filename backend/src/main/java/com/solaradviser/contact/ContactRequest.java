package com.solaradviser.contact;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A message from the Contact page. At least a phone number or an email is needed so we can reply. */
public record ContactRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @Size(max = 30, message = "Phone number is too long")
        @Pattern(regexp = "^$|^[+0-9 ()-]{6,30}$", message = "Phone number can only use digits, spaces, +, - and brackets")
        String phone,

        @Size(max = 254, message = "Email is too long")
        @Email(message = "Email must be a valid address")
        String email,

        @NotBlank(message = "Message is required")
        @Size(min = 10, max = 2000, message = "Message must be 10 to 2000 characters")
        String message) {

    @AssertTrue(message = "Please give a phone number or an email so we can reply")
    public boolean isReachable() {
        return !blank(phone) || !blank(email);
    }

    static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
