package com.expenseflow.util;

import com.expenseflow.enums.BudgetState;
import com.expenseflow.exception.ApiException;
import java.math.*;

public final class Money {
  private Money() {}

  public static BigDecimal positive(BigDecimal value) {
    if (value == null || value.signum() <= 0)
      throw ApiException.bad("Amount must be greater than zero");
    try {
      BigDecimal scaled = value.setScale(2, RoundingMode.UNNECESSARY);
      if (scaled.precision() > 19) throw ApiException.bad("Amount exceeds 17 integer digits");
      return scaled;
    } catch (ArithmeticException e) {
      throw ApiException.bad("Amount must have at most two decimal places");
    }
  }

  public static BudgetState state(BigDecimal limit, BigDecimal spent) {
    positive(limit);
    if (spent.compareTo(limit) > 0) return BudgetState.EXCEEDED;
    return spent.compareTo(limit.multiply(new BigDecimal("0.80"))) >= 0
        ? BudgetState.NEAR_LIMIT
        : BudgetState.BELOW_LIMIT;
  }

  public static BigDecimal percent(BigDecimal limit, BigDecimal spent) {
    return spent.multiply(new BigDecimal("100")).divide(limit, 2, RoundingMode.HALF_UP);
  }
}
