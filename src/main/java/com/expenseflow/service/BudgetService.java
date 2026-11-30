package com.expenseflow.service;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.entity.*;
import com.expenseflow.enums.TransactionType;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.*;
import com.expenseflow.util.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class BudgetService {
  private final BudgetRepository budgets;
  private final CategoryService categories;
  private final TransactionRepository transactions;

  public BudgetService(
      BudgetRepository budgets, CategoryService categories, TransactionRepository transactions) {
    this.budgets = budgets;
    this.categories = categories;
    this.transactions = transactions;
  }

  @Transactional
  public BudgetView create(Long userId, BudgetWrite request) {
    Budget b = new Budget();
    b.setUserId(userId);
    apply(b, userId, request, 0L);
    return Views.budget(budgets.saveAndFlush(b));
  }

  @Transactional
  public BudgetView update(Long userId, Long id, BudgetWrite request) {
    Budget b = owned(userId, id);
    apply(b, userId, request, id);
    return Views.budget(budgets.saveAndFlush(b));
  }

  private void apply(Budget b, Long userId, BudgetWrite r, Long exceptId) {
    Periods.month(r.month(), r.year());
    BigDecimal limit = Money.positive(r.limitAmount());
    Category c = categories.matching(userId, r.categoryId(), TransactionType.EXPENSE);
    if (budgets.existsByUserIdAndCategoryIdAndMonthAndYearAndIdNot(
        userId, r.categoryId(), r.month(), r.year(), exceptId))
      throw ApiException.conflict("Monthly budget already exists for this category");
    b.setCategory(c);
    b.setMonth(r.month());
    b.setYear(r.year());
    b.setLimitAmount(limit);
  }

  private Budget owned(Long userId, Long id) {
    return budgets.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.missing("Budget"));
  }

  @Transactional(readOnly = true)
  public List<BudgetView> list(Long userId) {
    return budgets.findAllByUserIdOrderByYearDescMonthDescIdAsc(userId).stream()
        .map(Views::budget)
        .toList();
  }

  @Transactional
  public void delete(Long userId, Long id) {
    budgets.delete(owned(userId, id));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public List<BudgetStatus> status(Long userId, int month, int year) {
    var period = Periods.month(month, year);
    // A HashMap joins a small aggregate result to budgets in O(categories + budgets).
    Map<Long, BigDecimal> spent = new HashMap<>();
    transactions
        .categoryTotals(userId, period.atDay(1), period.plusMonths(1).atDay(1))
        .forEach(row -> spent.put(row.getCategoryId(), row.getTotal()));
    return budgets.findByUserIdAndMonthAndYearOrderByIdAsc(userId, month, year).stream()
        .map(
            b -> {
              BigDecimal amount =
                  spent.getOrDefault(b.getCategory().getId(), new BigDecimal("0.00"));
              return new BudgetStatus(
                  b.getId(),
                  b.getCategory().getId(),
                  b.getCategory().getName(),
                  b.getLimitAmount(),
                  amount,
                  b.getLimitAmount().subtract(amount),
                  Money.percent(b.getLimitAmount(), amount),
                  Money.state(b.getLimitAmount(), amount));
            })
        .toList();
  }
}
