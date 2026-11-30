package com.expenseflow.service;

import com.expenseflow.config.JwtSettings;
import com.expenseflow.dto.Requests.*;
import com.expenseflow.dto.Responses.*;
import com.expenseflow.entity.User;
import com.expenseflow.exception.ApiException;
import com.expenseflow.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private final UserRepository users;
  private final PasswordEncoder passwords;
  private final JwtEncoder encoder;
  private final JwtSettings settings;
  private final String dummyHash;

  public AuthService(
      UserRepository users, PasswordEncoder passwords, JwtEncoder encoder, JwtSettings settings) {
    this.users = users;
    this.passwords = passwords;
    this.encoder = encoder;
    this.settings = settings;
    this.dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
  }

  @Transactional
  public Auth register(Register r) {
    String email = normalize(r.email());
    if (users.existsByEmail(email)) throw ApiException.conflict("Email already registered");
    User user = new User();
    user.setName(r.name().strip());
    user.setEmail(email);
    user.setPasswordHash(passwords.encode(r.password()));
    return token(users.saveAndFlush(user));
  }

  @Transactional(readOnly = true)
  public Auth login(Login r) {
    var found = users.findByEmail(normalize(r.email()));
    boolean correct =
        passwords.matches(r.password(), found.map(User::getPasswordHash).orElse(dummyHash));
    if (found.isEmpty() || !correct)
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    return token(found.get());
  }

  private Auth token(User u) {
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(settings.issuer())
            .subject(u.getId().toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(settings.ttlSeconds()))
            .build();
    String value =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    return new Auth(
        value, "Bearer", settings.ttlSeconds(), new UserView(u.getId(), u.getName(), u.getEmail()));
  }

  private String normalize(String email) {
    return email.strip().toLowerCase(Locale.ROOT);
  }
}
