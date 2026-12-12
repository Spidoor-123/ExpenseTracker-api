package com.sujay.expensetracker.expense;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    /** Body for create (POST) and full update (PUT). */
    public record ExpenseRequest(
            @NotBlank @Size(max = 100) String title,
            @Size(max = 500) String description,
            @NotNull @DecimalMin(value = "0.01") @DecimalMax(value = "9999999999.99")
            @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotNull Category category,
            @NotNull @PastOrPresent LocalDate date) {
    }

    public record ExpenseResponse(Long id, String title, String description, BigDecimal amount, Category category,
                                  LocalDate date, LocalDateTime createdAt, LocalDateTime updatedAt) {

        static ExpenseResponse from(Expense e) {
            return new ExpenseResponse(e.getId(), e.getTitle(), e.getDescription(), e.getAmount(), e.getCategory(),
                    e.getDate(), e.getCreatedAt(), e.getUpdatedAt());
        }
    }

    /** Optional filters for the list endpoint; every null field is ignored. */
    public record ExpenseFilter(Category category, LocalDate startDate, LocalDate endDate,
                                BigDecimal minAmount, BigDecimal maxAmount, String q) {
    }

    public record CategoryTotal(Category category, BigDecimal total, Long count) {
    }

    public record ExpenseSummary(LocalDate startDate, LocalDate endDate, BigDecimal total, long count,
                                 List<CategoryTotal> byCategory) {
    }
}
