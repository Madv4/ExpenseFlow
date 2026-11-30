package com.expenseflow.dto;

import com.expenseflow.enums.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public final class Responses {
  private Responses() {}

  public record UserView(Long id, String name, String email) {}

  public record Auth(String accessToken, String tokenType, long expiresIn, UserView user) {}

  public record CategoryView(Long id, String name, TransactionType type) {}

  public record TransactionView(
      Long id,
      Long categoryId,
      String category,
      String description,
      BigDecimal amount,
      TransactionType type,
      LocalDate transactionDate,
      Instant createdAt,
      Instant updatedAt) {}

  public record BudgetView(
      Long id, Long categoryId, String category, int month, int year, BigDecimal limitAmount) {}

  public record BudgetStatus(
      Long id,
      Long categoryId,
      String category,
      BigDecimal limitAmount,
      BigDecimal spent,
      BigDecimal remaining,
      BigDecimal utilizationPercent,
      BudgetState status) {}

  public record PageView<T>(
      List<T> content, int page, int size, long totalElements, int totalPages) {}

  public record Summary(
      int month,
      int year,
      BigDecimal totalIncome,
      BigDecimal totalExpenses,
      BigDecimal netSavings,
      List<BudgetStatus> budgets) {}

  public record CategoryTotal(Long categoryId, String category, BigDecimal total) {}

  public record MonthTotal(
      int month, BigDecimal totalIncome, BigDecimal totalExpenses, BigDecimal netSavings) {}
}
