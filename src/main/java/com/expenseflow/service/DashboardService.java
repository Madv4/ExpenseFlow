package com.expenseflow.service;

import com.expenseflow.dto.Responses.*;
import com.expenseflow.enums.TransactionType;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.TransactionRepository;
import com.expenseflow.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class DashboardService {
  private final TransactionRepository transactions;
  private final BudgetService budgets;

  public DashboardService(TransactionRepository transactions, BudgetService budgets) {
    this.transactions = transactions;
    this.budgets = budgets;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Summary summary(Long userId, int month, int year) {
    var p = Periods.month(month, year);
    BigDecimal income =
        transactions.total(userId, TransactionType.INCOME, p.atDay(1), p.plusMonths(1).atDay(1));
    BigDecimal expenses =
        transactions.total(userId, TransactionType.EXPENSE, p.atDay(1), p.plusMonths(1).atDay(1));
    return new Summary(
        month,
        year,
        income,
        expenses,
        income.subtract(expenses),
        budgets.status(userId, month, year));
  }

  @Transactional(readOnly = true)
  public List<CategoryTotal> breakdown(Long userId, int month, int year) {
    var p = Periods.month(month, year);
    return transactions.categoryTotals(userId, p.atDay(1), p.plusMonths(1).atDay(1)).stream()
        .map(r -> new CategoryTotal(r.getCategoryId(), r.getCategory(), r.getTotal()))
        .toList();
  }

  @Transactional(readOnly = true)
  public List<TransactionView> top(Long userId, int month, int year, int limit) {
    var p = Periods.month(month, year);
    if (limit < 1 || limit > 100) throw ApiException.bad("limit must be between 1 and 100");
    return transactions
        .findByUserIdAndTypeAndTransactionDateGreaterThanEqualAndTransactionDateLessThan(
            userId,
            TransactionType.EXPENSE,
            p.atDay(1),
            p.plusMonths(1).atDay(1),
            PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "amount").and(Sort.by("id"))))
        .stream()
        .map(Views::transaction)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<MonthTotal> trend(Long userId, int year) {
    Periods.year(year);
    Map<Integer, EnumMap<TransactionType, BigDecimal>> values = new HashMap<>();
    transactions
        .monthlyTotals(userId, LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1))
        .forEach(
            r ->
                values
                    .computeIfAbsent(r.getMonth(), m -> new EnumMap<>(TransactionType.class))
                    .put(r.getType(), r.getTotal()));
    List<MonthTotal> result = new ArrayList<>();
    for (int m = 1; m <= 12; m++) {
      var totals = values.getOrDefault(m, new EnumMap<>(TransactionType.class));
      BigDecimal income = totals.getOrDefault(TransactionType.INCOME, new BigDecimal("0.00"));
      BigDecimal expense = totals.getOrDefault(TransactionType.EXPENSE, new BigDecimal("0.00"));
      result.add(new MonthTotal(m, income, expense, income.subtract(expense)));
    }
    return result;
  }
}
