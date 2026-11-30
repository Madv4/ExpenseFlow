package com.expenseflow.controller;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AuthService auth;

  public AuthController(AuthService auth) {
    this.auth = auth;
  }

  @Operation(
      summary = "Register a user and issue an access token",
      security = {})
  @ApiResponse(responseCode = "201", description = "Registered")
  @ApiResponse(responseCode = "400", description = "Invalid name, email or password")
  @ApiResponse(responseCode = "409", description = "Email already registered")
  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public Auth register(@Valid @RequestBody Register request) {
    return auth.register(request);
  }

  @Operation(
      summary = "Authenticate and issue a short-lived access token",
      security = {})
  @ApiResponse(responseCode = "401", description = "Invalid credentials")
  @PostMapping("/login")
  public Auth login(@Valid @RequestBody Login request) {
    return auth.login(request);
  }
}
