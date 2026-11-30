package com.expenseflow.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.*;
import org.slf4j.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.*;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private ResponseEntity<ApiError> error(
      HttpStatus status, String message, HttpServletRequest req, Map<String, String> fields) {
    return ResponseEntity.status(status)
        .body(
            new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                req.getRequestURI(),
                fields));
  }

  @ExceptionHandler(ApiException.class)
  ResponseEntity<ApiError> domain(ApiException e, HttpServletRequest r) {
    return error(e.getStatus(), e.getMessage(), r, Map.of());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ApiError> validation(MethodArgumentNotValidException e, HttpServletRequest r) {
    Map<String, String> fields = new TreeMap<>();
    e.getBindingResult()
        .getFieldErrors()
        .forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
    return error(HttpStatus.BAD_REQUEST, "Request validation failed", r, fields);
  }

  @ExceptionHandler({
    ConstraintViolationException.class,
    HandlerMethodValidationException.class,
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class,
    HttpMessageNotReadableException.class
  })
  ResponseEntity<ApiError> invalid(Exception e, HttpServletRequest r) {
    return error(
        HttpStatus.BAD_REQUEST, "Invalid request value, date, type, or parameter", r, Map.of());
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<ApiError> conflict(DataIntegrityViolationException e, HttpServletRequest r) {
    return error(
        HttpStatus.CONFLICT, "A unique or reference constraint prevents this change", r, Map.of());
  }

  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<ApiError> denied(AccessDeniedException e, HttpServletRequest r) {
    return error(HttpStatus.FORBIDDEN, "Access denied", r, Map.of());
  }

  @ExceptionHandler(NoResourceFoundException.class)
  ResponseEntity<ApiError> missing(NoResourceFoundException e, HttpServletRequest r) {
    return error(HttpStatus.NOT_FOUND, "Endpoint not found", r, Map.of());
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<ApiError> method(HttpRequestMethodNotSupportedException e, HttpServletRequest r) {
    return error(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported", r, Map.of());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ApiError> unexpected(Exception e, HttpServletRequest r) {
    log.error("Unhandled request failure: {}", e.getClass().getSimpleName());
    return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", r, Map.of());
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  ResponseEntity<ApiError> unsupported(HttpMediaTypeNotSupportedException e, HttpServletRequest r) {
    return error(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use application/json for request bodies", r, Map.of());
  }

  @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
  ResponseEntity<ApiError> unacceptable(
      HttpMediaTypeNotAcceptableException e, HttpServletRequest r) {
    return error(
        HttpStatus.NOT_ACCEPTABLE, "Requested response media type is not available", r, Map.of());
  }
}
