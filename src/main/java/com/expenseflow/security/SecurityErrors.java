package com.expenseflow.security;

import com.expenseflow.exception.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.stereotype.Component;

@Component
public class SecurityErrors {
  private final ObjectMapper mapper;

  public SecurityErrors(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    if (status == HttpStatus.UNAUTHORIZED)
      response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
    mapper.writeValue(
        response.getOutputStream(),
        new ApiError(
            Instant.now(),
            status.value(),
            status.getReasonPhrase(),
            status == HttpStatus.UNAUTHORIZED
                ? "Authentication required or token invalid"
                : "Access denied",
            request.getRequestURI(),
            Map.of()));
  }
}
