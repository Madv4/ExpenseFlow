package com.expenseflow.controller;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.security.CurrentUser;
import com.expenseflow.service.*;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
  private final DashboardService dashboard;
  private final CurrentUser user;

  public DashboardController(DashboardService dashboard, CurrentUser user) {
    this.dashboard = dashboard;
    this.user = user;
  }

  @Operation(summary = "Monthly income, expenses, savings and budget utilization")
  @GetMapping("/summary")
  public Summary summary(@RequestParam int month, @RequestParam int year) {
    return dashboard.summary(user.id(), month, year);
  }

  @Operation(summary = "Monthly expense totals grouped by category")
  @GetMapping("/category-breakdown")
  public List<CategoryTotal> breakdown(@RequestParam int month, @RequestParam int year) {
    return dashboard.breakdown(user.id(), month, year);
  }

  @Operation(summary = "Largest expenses in a month; limit is 1..100")
  @GetMapping("/top-expenses")
  public List<TransactionView> top(
      @RequestParam int month,
      @RequestParam int year,
      @RequestParam(defaultValue = "5") int limit) {
    return dashboard.top(user.id(), month, year, limit);
  }

  @Operation(summary = "Twelve monthly totals, including months without transactions")
  @GetMapping("/monthly-trend")
  public List<MonthTotal> trend(@RequestParam int year) {
    return dashboard.trend(user.id(), year);
  }
}
