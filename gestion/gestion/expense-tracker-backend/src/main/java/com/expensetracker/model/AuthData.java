package com.expensetracker.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public final class AuthData {
    private AuthData() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 80) String name,
            @NotBlank @Email @Size(max = 254)
            @Pattern(regexp = "[^\\s@]+@[^\\s@]+\\.[^\\s@]+") String email,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record Credentials(
            @NotBlank @Email @Size(max = 254)
            @Pattern(regexp = "[^\\s@]+@[^\\s@]+\\.[^\\s@]+") String email,
            @NotBlank @Size(max = 72) String password) {
    }

    public record UserView(String name, String email, String role, boolean enabled) {
    }

    public record TokenView(String name, String email, String token, String role) {
    }

    public record ForgotPasswordRequest(
            @NotBlank @Email @Size(max = 254)
            @Pattern(regexp = "[^\\s@]+@[^\\s@]+\\.[^\\s@]+") String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 200) String token,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }
}
