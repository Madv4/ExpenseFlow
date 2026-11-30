package com.expenseflow.service;

import com.expenseflow.dto.*;
import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.entity.*;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.*;
import com.expenseflow.util.*;
import jakarta.persistence.EntityManager;
import java.io.*;
import java.util.Set;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class TransactionService {
  private final TransactionRepository transactions;
  private final CategoryService categories;
  private final EntityManager entityManager;
  private static final Set<String> SORT_FIELDS = Set.of("transactionDate", "amount");

  public TransactionService(
      TransactionRepository transactions, CategoryService categories, EntityManager entityManager) {
    this.transactions = transactions;
    this.categories = categories;
    this.entityManager = entityManager;
  }

  @Transactional
  public TransactionView create(Long userId, TransactionWrite request) {
    FinancialTransaction t = new FinancialTransaction();
    t.setUserId(userId);
    apply(t, userId, request);
    return Views.transaction(transactions.saveAndFlush(t));
  }

  @Transactional
  public TransactionView update(Long userId, Long id, TransactionWrite request) {
    FinancialTransaction t = owned(userId, id);
    apply(t, userId, request);
    return Views.transaction(transactions.saveAndFlush(t));
  }

  private void apply(FinancialTransaction t, Long userId, TransactionWrite request) {
    // Validate everything before mutating a managed entity.
    var amount = Money.positive(request.amount());
    Category c = categories.matching(userId, request.categoryId(), request.type());
    if (request.transactionDate() == null) throw ApiException.bad("Transaction date is required");
    t.setCategory(c);
    t.setAmount(amount);
    t.setDescription(request.description().strip());
    t.setType(request.type());
    t.setTransactionDate(request.transactionDate());
  }

  private FinancialTransaction owned(Long userId, Long id) {
    return transactions
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> ApiException.missing("Transaction"));
  }

  @Transactional(readOnly = true)
  public TransactionView get(Long userId, Long id) {
    return Views.transaction(owned(userId, id));
  }

  @Transactional
  public void delete(Long userId, Long id) {
    transactions.delete(owned(userId, id));
  }

  public Sort sort(String field, String direction) {
    if (!SORT_FIELDS.contains(field))
      throw ApiException.bad("sort must be transactionDate or amount");
    if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))
      throw ApiException.bad("direction must be asc or desc");
    return Sort.by(Sort.Direction.fromString(direction), field).and(Sort.by("id"));
  }

  public void validateFilter(Long userId, TransactionFilter f) {
    TransactionSpecifications.validate(f);
    if (f.categoryId() != null) categories.owned(userId, f.categoryId());
  }

  @Transactional(readOnly = true)
  public PageView<TransactionView> list(
      Long userId, TransactionFilter filter, int page, int size, String field, String direction) {
    validateFilter(userId, filter);
    if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE)
      throw ApiException.bad("page must be nonnegative, size 1..100, offset within integer range");
    Page<FinancialTransaction> result =
        transactions.findAll(
            TransactionSpecifications.owned(userId, filter),
            PageRequest.of(page, size, sort(field, direction)));
    return new PageView<>(
        result.map(Views::transaction).getContent(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public void export(Long userId, TransactionFilter filter, Writer writer) throws IOException {
    validateFilter(userId, filter);
    writer.write("transactionDate,type,category,description,amount\r\n");
    int page = 0;
    Page<FinancialTransaction> batch;
    do {
      batch =
          transactions.findAll(
              TransactionSpecifications.owned(userId, filter),
              PageRequest.of(page++, 500, Sort.by("transactionDate", "id")));
      for (FinancialTransaction t : batch) {
        writer.write(
            t.getTransactionDate()
                + ","
                + t.getType()
                + ","
                + Csv.cell(t.getCategory().getName())
                + ","
                + Csv.cell(t.getDescription())
                + ","
                + t.getAmount().toPlainString()
                + "\r\n");
      }
      writer.flush();
      entityManager.clear();
    } while (batch.hasNext());
  }
}
