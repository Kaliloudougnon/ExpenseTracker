package com.expensetracker.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class FinanceData {
    private FinanceData() {
    }

    public record CategoryInput(
            @NotBlank @Size(max = 60) String name,
            @NotBlank @Pattern(regexp = "#[0-9a-fA-F]{6}") String color,
            @NotBlank @Size(max = 32) @Pattern(regexp = "[^\\p{Cntrl}]+") String icon,
            @NotBlank @Pattern(regexp = "income|expense") String type) {
        public CategoryInput {
            name = name == null ? null : name.trim();
            icon = icon == null ? null : icon.trim();
        }
    }

    public record CategoryView(Long id, String name, String color, String icon, String type) {
    }

    public record TransactionInput(
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date,
            @NotBlank @Pattern(regexp = "income|expense") String type,
            @NotNull Long categoryId,
            String notes) {
        public TransactionInput {
            description = description == null ? null : description.trim();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record TransactionView(Long id, String description, BigDecimal amount, LocalDate date,
                                  String type, Long categoryId, String notes) {
    }

    public record BudgetInput(
            @NotNull Long categoryId,
            @NotBlank @Pattern(regexp = "(?!0000)\\d{4}-(0[1-9]|1[0-2])") String month,
            @NotNull @DecimalMin(value = "0", inclusive = false)
            @DecimalMax("999999999.99") @Digits(integer = 9, fraction = 2) BigDecimal limit) {
    }

    public record BudgetView(Long id, Long categoryId, String month, BigDecimal limit) {
    }
}
