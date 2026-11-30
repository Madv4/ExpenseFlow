package com.expenseflow.repository;

import com.expenseflow.dto.TransactionFilter;
import com.expenseflow.entity.FinancialTransaction;
import com.expenseflow.exception.ApiException;
import jakarta.persistence.criteria.Predicate;
import java.util.*;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {
  private TransactionSpecifications() {}

  public static void validate(TransactionFilter f) {
    if (f.from() != null && f.to() != null && f.from().isAfter(f.to()))
      throw ApiException.bad("from must be on or before to");
    if (f.minAmount() != null
        && f.maxAmount() != null
        && f.minAmount().compareTo(f.maxAmount()) > 0)
      throw ApiException.bad("minAmount must not exceed maxAmount");
  }

  public static Specification<FinancialTransaction> owned(Long userId, TransactionFilter f) {
    validate(f);
    return (root, query, cb) -> {
      // Fetch the to-one category only for data queries, never count queries.
      if (query.getResultType() != Long.class && query.getResultType() != long.class)
        root.fetch("category");
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(cb.equal(root.get("userId"), userId));
      if (f.type() != null) predicates.add(cb.equal(root.get("type"), f.type()));
      if (f.categoryId() != null)
        predicates.add(cb.equal(root.get("category").get("id"), f.categoryId()));
      if (f.from() != null)
        predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), f.from()));
      if (f.to() != null) predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), f.to()));
      if (f.minAmount() != null)
        predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), f.minAmount()));
      if (f.maxAmount() != null)
        predicates.add(cb.lessThanOrEqualTo(root.get("amount"), f.maxAmount()));
      if (f.keyword() != null && !f.keyword().isBlank()) {
        String literal =
            f.keyword()
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        predicates.add(cb.like(cb.lower(root.get("description")), "%" + literal + "%", '!'));
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }
}
