package com.expenseflow.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
  public Long id() {
    Jwt token = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    return Long.valueOf(token.getSubject());
  }
}
