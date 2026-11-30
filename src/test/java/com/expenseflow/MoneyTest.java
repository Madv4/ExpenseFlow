package com.expenseflow;

import static org.assertj.core.api.Assertions.*;

import com.expenseflow.enums.BudgetState;
import com.expenseflow.exception.ApiException;
import com.expenseflow.util.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {
  @ParameterizedTest
  @CsvSource({
    "0,BELOW_LIMIT",
    "3999.99,BELOW_LIMIT",
    "4000,NEAR_LIMIT",
    "5000,NEAR_LIMIT",
    "5000.01,EXCEEDED",
    "5500,EXCEEDED"
  })
  void thresholdsAreExact(String spent, BudgetState state) {
    assertThat(Money.state(new BigDecimal("5000"), new BigDecimal(spent))).isEqualTo(state);
  }

  @ParameterizedTest
  @CsvSource({"0", "-0.01", "1.001", "100000000000000000.00"})
  void rejectsInvalidAmounts(String amount) {
    assertThatThrownBy(() -> Money.positive(new BigDecimal(amount)))
        .isInstanceOf(ApiException.class);
  }

  @Test
  void requiresAmount() {
    assertThatThrownBy(() -> Money.positive(null)).isInstanceOf(ApiException.class);
  }

  @Test
  void decimalArithmeticIsExact() {
    assertThat(Money.positive(new BigDecimal("0.10")).add(Money.positive(new BigDecimal("0.20"))))
        .isEqualByComparingTo("0.30");
    assertThat(Money.percent(new BigDecimal("5000"), new BigDecimal("5500")))
        .isEqualByComparingTo("110.00");
    assertThat(new BigDecimal("5000").subtract(new BigDecimal("5500")))
        .isEqualByComparingTo("-500");
  }
}
