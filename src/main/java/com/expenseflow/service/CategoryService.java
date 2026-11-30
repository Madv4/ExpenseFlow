package com.expenseflow.service;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.entity.Category;
import com.expenseflow.enums.TransactionType;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.*;
import com.expenseflow.util.Views;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {
  private final CategoryRepository categories;
  private final TransactionRepository transactions;
  private final BudgetRepository budgets;

  public CategoryService(
      CategoryRepository categories, TransactionRepository transactions, BudgetRepository budgets) {
    this.categories = categories;
    this.transactions = transactions;
    this.budgets = budgets;
  }

  public Category owned(Long userId, Long id) {
    return categories
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> ApiException.missing("Category"));
  }

  public Category matching(Long userId, Long id, TransactionType type) {
    Category c = owned(userId, id);
    if (c.getType() != type) throw ApiException.bad("Category type must match transaction type");
    return c;
  }

  @Transactional
  public CategoryView create(Long userId, CategoryCreate request) {
    String name = request.name().strip();
    unique(userId, request.type(), name, null);
    Category c = new Category();
    c.setUserId(userId);
    c.setName(name);
    c.setType(request.type());
    return Views.category(categories.saveAndFlush(c));
  }

  @Transactional(readOnly = true)
  public List<CategoryView> list(Long userId, TransactionType type) {
    return categories.findAllByUserIdOrderByNameAsc(userId).stream()
        .filter(c -> type == null || c.getType() == type)
        .map(Views::category)
        .toList();
  }

  @Transactional
  public CategoryView rename(Long userId, Long id, CategoryRename request) {
    Category c = owned(userId, id);
    String name = request.name().strip();
    unique(userId, c.getType(), name, id);
    c.setName(name);
    return Views.category(categories.saveAndFlush(c));
  }

  @Transactional
  public void delete(Long userId, Long id) {
    Category c = owned(userId, id);
    if (transactions.existsByUserIdAndCategoryId(userId, id)
        || budgets.existsByUserIdAndCategoryId(userId, id))
      throw ApiException.conflict("Category is referenced by transactions or budgets");
    categories.delete(c);
    categories.flush();
  }

  private void unique(Long userId, TransactionType type, String name, Long exceptId) {
    if (name.isBlank()) throw ApiException.bad("Category name must not be blank");
    if (categories.duplicate(userId, type, name, exceptId))
      throw ApiException.conflict("Category name already exists for this type");
  }
}
