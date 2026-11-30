package com.expenseflow.controller;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.security.CurrentUser;
import com.expenseflow.service.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {
  private final BudgetService budgets;
  private final CurrentUser user;

  public BudgetController(BudgetService budgets, CurrentUser user) {
    this.budgets = budgets;
    this.user = user;
  }

  @Operation(summary = "Create a monthly expense-category budget")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public BudgetView create(@Valid @RequestBody BudgetWrite r) {
    return budgets.create(user.id(), r);
  }

  @Operation(summary = "List all your budgets")
  @GetMapping
  public List<BudgetView> list() {
    return budgets.list(user.id());
  }

  @Operation(summary = "Calculate monthly spending and warnings from persisted expenses")
  @GetMapping("/status")
  public List<BudgetStatus> status(@RequestParam int month, @RequestParam int year) {
    return budgets.status(user.id(), month, year);
  }

  @Operation(summary = "Replace a monthly budget")
  @PutMapping("/{id}")
  public BudgetView update(@PathVariable Long id, @Valid @RequestBody BudgetWrite r) {
    return budgets.update(user.id(), id, r);
  }

  @Operation(summary = "Delete one of your budgets")
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    budgets.delete(user.id(), id);
  }
}
