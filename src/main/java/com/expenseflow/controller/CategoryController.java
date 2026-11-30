package com.expenseflow.controller;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.enums.TransactionType;
import com.expenseflow.security.CurrentUser;
import com.expenseflow.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
  private final CategoryService categories;
  private final CurrentUser user;

  public CategoryController(CategoryService categories, CurrentUser user) {
    this.categories = categories;
    this.user = user;
  }

  @Operation(summary = "Create a personal income or expense category")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CategoryView create(@Valid @RequestBody CategoryCreate r) {
    return categories.create(user.id(), r);
  }

  @Operation(summary = "List your categories, optionally by type")
  @GetMapping
  public List<CategoryView> list(@RequestParam(required = false) TransactionType type) {
    return categories.list(user.id(), type);
  }

  @Operation(summary = "Rename a category; its type is immutable")
  @PutMapping("/{id}")
  public CategoryView rename(@PathVariable Long id, @Valid @RequestBody CategoryRename r) {
    return categories.rename(user.id(), id, r);
  }

  @Operation(summary = "Delete an unreferenced category")
  @ApiResponse(responseCode = "409", description = "Referenced by a transaction or budget")
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id) {
    categories.delete(user.id(), id);
  }
}
