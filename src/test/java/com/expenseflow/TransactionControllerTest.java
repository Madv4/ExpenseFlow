package com.expenseflow;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.expenseflow.config.SecurityConfig;
import com.expenseflow.controller.TransactionController;
import com.expenseflow.exception.ApiException;
import com.expenseflow.security.*;
import com.expenseflow.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransactionController.class)
@Import({SecurityConfig.class, SecurityErrors.class, CurrentUser.class})
@TestPropertySource(
    properties = {
      "security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
      "security.jwt.ttl-seconds=900",
      "security.jwt.issuer=expenseflow"
    })
class TransactionControllerTest {
  @Autowired MockMvc mvc;
  @MockitoBean TransactionService service;

  @Test
  void rejectsUnsupportedRequestMediaType() throws Exception {
    mvc.perform(
            post("/api/transactions")
                .with(jwt().jwt(j -> j.subject("1")))
                .contentType("text/plain")
                .content("invalid"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.status").value(415));
    verifyNoInteractions(service);
  }

  @Test
  void requiresAuthentication() throws Exception {
    mvc.perform(get("/api/transactions"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.path").value("/api/transactions"));
    verifyNoInteractions(service);
  }

  @Test
  void validatesBodyBeforeCallingService() throws Exception {
    mvc.perform(
            post("/api/transactions")
                .with(jwt().jwt(j -> j.subject("1")))
                .contentType("application/json")
                .content("{\"categoryId\":1}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors.amount").exists());
    verifyNoInteractions(service);
  }

  @Test
  void scopedMissingResourceUsesConsistentError() throws Exception {
    when(service.get(1L, 9L)).thenThrow(ApiException.missing("Transaction"));
    mvc.perform(get("/api/transactions/9").with(jwt().jwt(j -> j.subject("1"))))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Transaction not found"));
  }

  @Test
  void deleteReturnsNoContent() throws Exception {
    mvc.perform(delete("/api/transactions/9").with(jwt().jwt(j -> j.subject("1"))))
        .andExpect(status().isNoContent());
    verify(service).delete(1L, 9L);
  }
}
