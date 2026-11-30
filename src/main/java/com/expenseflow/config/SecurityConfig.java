package com.expenseflow.config;

import com.expenseflow.security.SecurityErrors;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableConfigurationProperties(JwtSettings.class)
public class SecurityConfig {
  @Bean
  SecretKey signingKey(JwtSettings settings) {
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(settings.secret());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("JWT_SECRET must be valid Base64");
    }
    if (bytes.length < 32)
      throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes");
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean
  JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  JwtDecoder jwtDecoder(SecretKey key, JwtSettings settings) {
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    OAuth2TokenValidator<Jwt> subject =
        token -> {
          try {
            if (Long.parseLong(token.getSubject()) > 0 && token.getExpiresAt() != null)
              return OAuth2TokenValidatorResult.success();
          } catch (RuntimeException ignored) {
          }
          return OAuth2TokenValidatorResult.failure(
              new OAuth2Error("invalid_token", "Invalid subject or expiration", null));
        };
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(Duration.ZERO),
            new JwtIssuerValidator(settings.issuer()),
            subject));
    return decoder;
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  SecurityFilterChain security(HttpSecurity http, SecurityErrors errors) throws Exception {
    return http.csrf(c -> c.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(c -> c.disable())
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/api/auth/register",
                        "/api/auth/login",
                        "/actuator/health",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint((r, s, x) -> errors.write(r, s, HttpStatus.UNAUTHORIZED))
                    .accessDeniedHandler((r, s, x) -> errors.write(r, s, HttpStatus.FORBIDDEN)))
        .oauth2ResourceServer(
            o ->
                o.jwt(j -> {})
                    .authenticationEntryPoint(
                        (r, s, x) -> errors.write(r, s, HttpStatus.UNAUTHORIZED))
                    .accessDeniedHandler((r, s, x) -> errors.write(r, s, HttpStatus.FORBIDDEN)))
        .build();
  }
}
