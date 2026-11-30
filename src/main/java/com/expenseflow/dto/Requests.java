package com.expenseflow.dto;

import com.expenseflow.enums.TransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class Requests {
  private Requests() {}

  public record Register(
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank
          @Size(min = 10, max = 72)
          @Pattern(
              regexp = "[\\x20-\\x7E]+",
              message = "must contain printable ASCII characters (BCrypt byte limit)")
          String password) {}

  public record Login(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank
          @Size(max = 72)
          @Pattern(regexp = "[\\x20-\\x7E]+", message = "must contain printable ASCII characters")
          String password) {}

  public record CategoryCreate(
      @NotBlank @Size(max = 80) String name, @NotNull TransactionType type) {}

  public record CategoryRename(@NotBlank @Size(max = 80) String name) {}

  public record TransactionWrite(
      @NotNull @Positive Long categoryId,
      @NotBlank @Size(max = 500) String description,
      @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 17, fraction = 2)
          BigDecimal amount,
      @NotNull TransactionType type,
      @NotNull LocalDate transactionDate) {}

  public record BudgetWrite(
      @NotNull @Positive Long categoryId,
      @Min(1) @Max(12) int month,
      @Min(1900) @Max(9999) int year,
      @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 17, fraction = 2)
          BigDecimal limitAmount) {}
}
