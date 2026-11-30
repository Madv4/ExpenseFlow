package com.expenseflow.util;

import com.expenseflow.dto.Responses.*;
import com.expenseflow.entity.*;

public final class Views {
  private Views() {}

  public static CategoryView category(Category c) {
    return new CategoryView(c.getId(), c.getName(), c.getType());
  }

  public static TransactionView transaction(FinancialTransaction t) {
    return new TransactionView(
        t.getId(),
        t.getCategory().getId(),
        t.getCategory().getName(),
        t.getDescription(),
        t.getAmount(),
        t.getType(),
        t.getTransactionDate(),
        t.getCreatedAt(),
        t.getUpdatedAt());
  }

  public static BudgetView budget(Budget b) {
    return new BudgetView(
        b.getId(),
        b.getCategory().getId(),
        b.getCategory().getName(),
        b.getMonth(),
        b.getYear(),
        b.getLimitAmount());
  }
}
