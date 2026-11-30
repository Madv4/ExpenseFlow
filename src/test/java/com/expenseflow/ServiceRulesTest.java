package com.expenseflow;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.expenseflow.dto.*;
import com.expenseflow.dto.Requests.*;
import com.expenseflow.entity.*;
import com.expenseflow.enums.*;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.*;
import com.expenseflow.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ServiceRulesTest {
  @Mock CategoryRepository categories;
  @Mock TransactionRepository transactions;
  @Mock BudgetRepository budgets;
  CategoryService service;

  @BeforeEach
  void setup() {
    service = new CategoryService(categories, transactions, budgets);
  }

  @Test
  void foreignCategoryIsNotFoundUsingScopedQuery() {
    when(categories.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.matching(1L, 9L, TransactionType.EXPENSE))
        .isInstanceOf(ApiException.class)
        .hasMessage("Category not found");
    verify(categories).findByIdAndUserId(9L, 1L);
  }

  @Test
  void refusesIncomeCategoryForExpense() {
    Category c = new Category();
    c.setType(TransactionType.INCOME);
    when(categories.findByIdAndUserId(9L, 1L)).thenReturn(Optional.of(c));
    assertThatThrownBy(() -> service.matching(1L, 9L, TransactionType.EXPENSE))
        .isInstanceOf(ApiException.class)
        .hasMessageContaining("type must match");
  }

  @Test
  void preventsDeletionOfReferencedCategory() {
    when(categories.findByIdAndUserId(9L, 1L)).thenReturn(Optional.of(new Category()));
    when(transactions.existsByUserIdAndCategoryId(1L, 9L)).thenReturn(true);
    assertThatThrownBy(() -> service.delete(1L, 9L))
        .isInstanceOf(ApiException.class)
        .hasMessageContaining("referenced");
    verify(categories, never()).delete(any());
  }

  @Test
  void invalidAmountNeverReachesPersistence() {
    TransactionService tx =
        new TransactionService(
            transactions, service, mock(jakarta.persistence.EntityManager.class));
    var r =
        new TransactionWrite(
            9L, "Meal", BigDecimal.ZERO, TransactionType.EXPENSE, LocalDate.of(2026, 11, 1));
    assertThatThrownBy(() -> tx.create(1L, r)).isInstanceOf(ApiException.class);
    verifyNoInteractions(transactions, categories);
  }

  @Test
  void filterRejectsInvertedRanges() {
    var f =
        new TransactionFilter(
            null, null, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 1), null, null, null);
    assertThatThrownBy(() -> TransactionSpecifications.validate(f))
        .isInstanceOf(ApiException.class);
    var amount =
        new TransactionFilter(null, null, null, null, BigDecimal.TEN, BigDecimal.ONE, null);
    assertThatThrownBy(() -> TransactionSpecifications.validate(amount))
        .isInstanceOf(ApiException.class);
  }

  @Test
  void sortWhitelistRejectsUnknownFieldsAndDirections() {
    TransactionService tx =
        new TransactionService(
            transactions, service, mock(jakarta.persistence.EntityManager.class));
    assertThatThrownBy(() -> tx.sort("userId", "asc")).isInstanceOf(ApiException.class);
    assertThatThrownBy(() -> tx.sort("amount", "sideways")).isInstanceOf(ApiException.class);
    assertThat(tx.sort("amount", "desc").getOrderFor("id")).isNotNull();
  }
}
