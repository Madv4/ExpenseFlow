package com.expenseflow.repository;

import com.expenseflow.entity.Budget;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
  @EntityGraph(attributePaths = "category")
  Optional<Budget> findByIdAndUserId(Long id, Long userId);

  @EntityGraph(attributePaths = "category")
  List<Budget> findAllByUserIdOrderByYearDescMonthDescIdAsc(Long userId);

  @EntityGraph(attributePaths = "category")
  List<Budget> findByUserIdAndMonthAndYearOrderByIdAsc(Long userId, int month, int year);

  boolean existsByUserIdAndCategoryId(Long userId, Long categoryId);

  boolean existsByUserIdAndCategoryIdAndMonthAndYearAndIdNot(
      Long userId, Long categoryId, int month, int year, Long id);
}
