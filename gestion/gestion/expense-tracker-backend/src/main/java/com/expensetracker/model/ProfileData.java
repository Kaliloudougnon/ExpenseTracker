package com.expensetracker.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileData(
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Email @Size(max = 254)
        @Pattern(regexp = "[^\\s@]+@[^\\s@]+\\.[^\\s@]+") String email,
        @NotBlank @Pattern(regexp = "EUR|USD|XOF") String currency,
        @Size(max = 699075) String photo) {

    public ProfileData(String name, String email, String currency) {
        this(name, email, currency, null);
    }

    public ProfileData {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
    }
}
