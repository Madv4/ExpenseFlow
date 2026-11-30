package com.expenseflow.util;

import com.expenseflow.exception.ApiException;
import java.time.*;

public final class Periods {
  private Periods() {}

  public static YearMonth month(int month, int year) {
    year(year);
    if (month < 1 || month > 12) throw ApiException.bad("Month must be between 1 and 12");
    return YearMonth.of(year, month);
  }

  public static int year(int year) {
    if (year < 1900 || year > 9999) throw ApiException.bad("Year must be between 1900 and 9999");
    return year;
  }
}
