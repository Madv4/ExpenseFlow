package com.expenseflow.dto;

import com.expenseflow.enums.TransactionType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record TransactionFilter(
    TransactionType type,
    @Positive Long categoryId,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
    @DecimalMin("0") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
    @DecimalMin("0") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
    @Size(max = 200) String keyword) {}
