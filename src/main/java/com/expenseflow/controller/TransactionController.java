package com.expenseflow.controller;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.dto.TransactionFilter;
import com.expenseflow.security.CurrentUser;
import com.expenseflow.service.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {
  private final TransactionService transactions;
  private final CurrentUser user;

  public TransactionController(TransactionService transactions, CurrentUser user) {
    this.transactions = transactions;
    this.user = user;
  }

  @Operation(summary = "Record income or expense; exceeding a budget is allowed")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TransactionView create(@Valid @RequestBody TransactionWrite r) {
    return transactions.create(user.id(), r);
  }

  @Operation(
      summary = "Filter and page your transactions; dates are inclusive, page starts at zero")
  @GetMapping
  public PageView<TransactionView> list(
      @Valid @ParameterObject @ModelAttribute TransactionFilter filter,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "transactionDate") String sort,
      @RequestParam(defaultValue = "desc") String direction) {
    return transactions.list(user.id(), filter, page, size, sort, direction);
  }

  @Operation(summary = "Get one of your transactions")
  @GetMapping("/{id}")
  public TransactionView get(@PathVariable Long id) {
    return transactions.get(user.id(), id);
  }

  @Operation(summary = "Replace a transaction; ownership and category type are checked")
  @PutMapping("/{id}")
  public TransactionView update(@PathVariable Long id, @Valid @RequestBody TransactionWrite r) {
    return transactions.update(user.id(), id, r);
  }

  @Operation(summary = "Delete one of your transactions")
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    transactions.delete(user.id(), id);
  }

  @Operation(summary = "Export all matching transactions as formula-safe UTF-8 CSV")
  @GetMapping(value = "/export", produces = "text/csv")
  public ResponseEntity<StreamingResponseBody> export(
      @Valid @ParameterObject @ModelAttribute TransactionFilter filter) {
    Long userId = user.id();
    transactions.validateFilter(userId, filter);
    StreamingResponseBody body =
        out -> {
          Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
          transactions.export(userId, filter, writer);
        };
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transactions.csv")
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(body);
  }
}
