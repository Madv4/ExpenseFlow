package com.expenseflow.repository;

import com.expenseflow.entity.FinancialTransaction;
import com.expenseflow.enums.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository
    extends JpaRepository<FinancialTransaction, Long>,
        JpaSpecificationExecutor<FinancialTransaction> {
  @EntityGraph(attributePaths = "category")
  Optional<FinancialTransaction> findByIdAndUserId(Long id, Long userId);

  boolean existsByUserIdAndCategoryId(Long userId, Long categoryId);

  @Query(
      "select coalesce(sum(t.amount),0) from FinancialTransaction t where t.userId=:userId and"
          + " t.type=:type and t.transactionDate>=:start and t.transactionDate<:end")
  BigDecimal total(
      @Param("userId") Long userId,
      @Param("type") TransactionType type,
      @Param("start") LocalDate start,
      @Param("end") LocalDate end);

  interface CategorySum {
    Long getCategoryId();

    String getCategory();

    BigDecimal getTotal();
  }

  @Query(
      "select t.category.id as categoryId, t.category.name as category, sum(t.amount) as total from"
          + " FinancialTransaction t where t.userId=:userId and"
          + " t.type=com.expenseflow.enums.TransactionType.EXPENSE and t.transactionDate>=:start"
          + " and t.transactionDate<:end group by t.category.id,t.category.name order by"
          + " sum(t.amount) desc,t.category.id")
  List<CategorySum> categoryTotals(
      @Param("userId") Long userId, @Param("start") LocalDate start, @Param("end") LocalDate end);

  interface MonthSum {
    Integer getMonth();

    TransactionType getType();

    BigDecimal getTotal();
  }

  @Query(
      "select month(t.transactionDate) as month, t.type as type, sum(t.amount) as total from"
          + " FinancialTransaction t where t.userId=:userId and t.transactionDate>=:start and"
          + " t.transactionDate<:end group by month(t.transactionDate),t.type")
  List<MonthSum> monthlyTotals(
      @Param("userId") Long userId, @Param("start") LocalDate start, @Param("end") LocalDate end);

  @EntityGraph(attributePaths = "category")
  List<FinancialTransaction>
      findByUserIdAndTypeAndTransactionDateGreaterThanEqualAndTransactionDateLessThan(
          Long userId, TransactionType type, LocalDate start, LocalDate end, Pageable pageable);
}
