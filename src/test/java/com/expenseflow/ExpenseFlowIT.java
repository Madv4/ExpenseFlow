package com.expenseflow;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.expenseflow.dto.Requests.*;
import com.expenseflow.enums.TransactionType;
import com.expenseflow.repository.UserRepository;
import com.expenseflow.service.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(
    properties = {
      "security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
      "springdoc.api-docs.enabled=true",
      "springdoc.swagger-ui.enabled=true"
    })
@AutoConfigureMockMvc
@Testcontainers
@Import(ExpenseFlowIT.RollbackConfig.class)
class ExpenseFlowIT {
  @Test
  void registrationValidatesNameEmailAndPassword() throws Exception {
    JsonNode error =
        call(
            post("/api/auth/register"),
            null,
            Map.of("name", " ", "email", "not-an-email", "password", "short"),
            400);
    assertThat(error.get("fieldErrors").has("name")).isTrue();
    assertThat(error.get("fieldErrors").has("email")).isTrue();
    assertThat(error.get("fieldErrors").has("password")).isTrue();
    call(
        post("/api/auth/register"),
        null,
        Map.of("name", "Student", "email", "new@example.com", "password", "Password123é"),
        400);
    assertThat(users.count()).isEqualTo(2);
  }

  @Test
  void csvExportCrossesBatchBoundaryWithoutMissingOrRepeatingRows() throws Exception {
    jdbc.update(
        """
        INSERT INTO financial_transactions(user_id,category_id,description,amount,type,transaction_date,created_at,updated_at)
        SELECT 1, ?, 'Row ' || n, 1.25, 'EXPENSE', DATE '2026-11-15', now(), now()
        FROM generate_series(1,501) n
        """,
        food);
    MvcResult pending =
        mvc.perform(get("/api/transactions/export").header("Authorization", "Bearer " + alice))
            .andExpect(request().asyncStarted())
            .andReturn();
    String csv =
        mvc.perform(asyncDispatch(pending))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    List<String> rows = csv.lines().toList();
    assertThat(rows).hasSize(502);
    assertThat(new HashSet<>(rows.subList(1, rows.size()))).hasSize(501);
    assertThat(rows.get(1)).contains("Row 1");
    assertThat(rows.get(501)).contains("Row 501");
  }

  @Test
  void databaseEnforcesBudgetAndEmailUniqueness() throws Exception {
    call(post("/api/budgets"), alice, budget(11, "5000"), 201);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
                    INSERT INTO budgets(user_id,category_id,month,year,limit_amount,created_at,updated_at)
                    VALUES (1,?,11,2026,1,now(),now())
                    """,
                    food))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
                    INSERT INTO app_users(name,email,password_hash,created_at,updated_at)
                    VALUES ('Duplicate','alice@example.com','test hash',now(),now())
                    """))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
  }

  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired UserRepository users;
  @Autowired PasswordEncoder passwords;
  @Autowired JwtEncoder encoder;
  @Autowired RollbackProbe rollback;
  @Autowired PlatformTransactionManager manager;
  String alice, bob;
  long food, salary;

  @BeforeEach
  void setup() throws Exception {
    jdbc.execute(
        "TRUNCATE budgets,financial_transactions,categories,app_users RESTART IDENTITY CASCADE");
    alice = register("alice@example.com");
    bob = register("bob@example.com");
    food = category(alice, "Food", "EXPENSE");
    salary = category(alice, "Salary", "INCOME");
  }

  String register(String email) throws Exception {
    return call(
            post("/api/auth/register"),
            null,
            Map.of("name", "Student", "email", email, "password", "Password123!"),
            201)
        .get("accessToken")
        .asText();
  }

  long category(String token, String name, String type) throws Exception {
    return call(post("/api/categories"), token, Map.of("name", name, "type", type), 201)
        .get("id")
        .asLong();
  }

  Map<String, Object> tx(
      long category, String amount, String description, String type, String date) {
    return Map.of(
        "categoryId",
        category,
        "amount",
        new BigDecimal(amount),
        "description",
        description,
        "type",
        type,
        "transactionDate",
        date);
  }

  long expense(String amount) throws Exception {
    return call(
            post("/api/transactions"),
            alice,
            tx(food, amount, "Lunch", "EXPENSE", "2026-11-15"),
            201)
        .get("id")
        .asLong();
  }

  Map<String, Object> budget(int month, String amount) {
    return Map.of(
        "categoryId", food, "month", month, "year", 2026, "limitAmount", new BigDecimal(amount));
  }

  JsonNode call(MockHttpServletRequestBuilder request, String token, Object body, int expected)
      throws Exception {
    if (token != null) request.header("Authorization", "Bearer " + token);
    if (body != null) request.contentType("application/json").content(json.writeValueAsBytes(body));
    MvcResult result = mvc.perform(request).andExpect(status().is(expected)).andReturn();
    String content = result.getResponse().getContentAsString();
    return content.isBlank() ? json.nullNode() : json.readTree(content);
  }

  JsonNode budgetStatus() throws Exception {
    return call(get("/api/budgets/status?month=11&year=2026"), alice, null, 200).get(0);
  }

  @Test
  void registrationLoginAndPasswordStorage() throws Exception {
    JsonNode login =
        call(
            post("/api/auth/login"),
            null,
            Map.of("email", "ALICE@example.com", "password", "Password123!"),
            200);
    assertThat(login.get("tokenType").asText()).isEqualTo("Bearer");
    assertThat(login.get("user").has("passwordHash")).isFalse();
    var user = users.findByEmail("alice@example.com").orElseThrow();
    assertThat(user.getPasswordHash()).isNotEqualTo("Password123!");
    assertThat(passwords.matches("Password123!", user.getPasswordHash())).isTrue();
    call(
        post("/api/auth/login"),
        null,
        Map.of("email", "alice@example.com", "password", "wrong"),
        401);
    call(
        post("/api/auth/login"),
        null,
        Map.of("email", "missing@example.com", "password", "wrong"),
        401);
    call(
        post("/api/auth/register"),
        null,
        Map.of("name", "A", "email", "ALICE@example.com", "password", "Password123!"),
        409);
  }

  @Test
  void categoriesArePersonalUniqueAndRenamable() throws Exception {
    call(post("/api/categories"), alice, Map.of("name", " food ", "type", "EXPENSE"), 409);
    category(bob, "Food", "EXPENSE");
    category(alice, "Food", "INCOME");
    call(put("/api/categories/" + food), alice, Map.of("name", "Meals"), 200);
    assertThat(
            call(get("/api/categories?type=EXPENSE"), alice, null, 200).get(0).get("name").asText())
        .isEqualTo("Meals");
    long spare = category(alice, "Spare", "EXPENSE");
    call(delete("/api/categories/" + spare), alice, null, 204);
    call(put("/api/categories/" + food), bob, Map.of("name", "Stolen"), 404);
    call(delete("/api/categories/" + food), bob, null, 404);
  }

  @Test
  void transactionLifecycleAndUserIsolation() throws Exception {
    long id = expense("120.50");
    assertThat(call(get("/api/transactions/" + id), alice, null, 200).get("amount").decimalValue())
        .isEqualByComparingTo("120.50");
    call(get("/api/transactions/" + id), bob, null, 404);
    call(put("/api/transactions/" + id), bob, tx(food, "2", "Steal", "EXPENSE", "2026-11-15"), 404);
    call(delete("/api/transactions/" + id), bob, null, 404);
    assertThat(call(get("/api/transactions"), bob, null, 200).get("totalElements").asInt())
        .isZero();
    call(
        put("/api/transactions/" + id),
        alice,
        tx(food, "140.25", "Dinner", "EXPENSE", "2026-11-16"),
        200);
    assertThat(call(get("/api/transactions/" + id), alice, null, 200).get("description").asText())
        .isEqualTo("Dinner");
    call(delete("/api/categories/" + food), alice, null, 409);
    call(delete("/api/transactions/" + id), alice, null, 204);
    call(get("/api/transactions/" + id), alice, null, 404);
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "1.001", "100000000000000000"})
  void invalidAmountsAreRejected(String amount) throws Exception {
    call(post("/api/transactions"), alice, tx(food, amount, "Bad", "EXPENSE", "2026-11-15"), 400);
    assertThat(jdbc.queryForObject("select count(*) from financial_transactions", Long.class))
        .isZero();
  }

  @Test
  void missingCategoryWrongTypeForeignCategoryAndInvalidDate() throws Exception {
    call(post("/api/transactions"), alice, tx(999, "1", "Bad", "EXPENSE", "2026-11-15"), 404);
    call(post("/api/transactions"), bob, tx(food, "1", "Bad", "EXPENSE", "2026-11-15"), 404);
    call(post("/api/transactions"), alice, tx(salary, "1", "Bad", "EXPENSE", "2026-11-15"), 400);
    call(post("/api/transactions"), alice, tx(food, "1", "Bad", "EXPENSE", "2026-02-30"), 400);
    call(
        post("/api/transactions"),
        alice,
        Map.of(
            "amount", 1, "description", "Bad", "type", "EXPENSE", "transactionDate", "2026-11-15"),
        400);
    call(post("/api/transactions"), alice, tx(food, "1", "Bad", "UNKNOWN", "2026-11-15"), 400);
  }

  @Test
  void budgetExceedingAndExpenseEditsRecalculateStatus() throws Exception {
    long b = call(post("/api/budgets"), alice, budget(11, "5000"), 201).get("id").asLong();
    expense("1000");
    expense("1500");
    long last = expense("3000");
    assertThat(budgetStatus().get("spent").decimalValue()).isEqualByComparingTo("5500");
    assertThat(budgetStatus().get("remaining").decimalValue()).isEqualByComparingTo("-500");
    assertThat(budgetStatus().get("status").asText()).isEqualTo("EXCEEDED");
    call(
        put("/api/transactions/" + last),
        alice,
        tx(food, "2000", "Changed", "EXPENSE", "2026-11-15"),
        200);
    assertThat(budgetStatus().get("status").asText()).isEqualTo("NEAR_LIMIT");
    call(delete("/api/transactions/" + last), alice, null, 204);
    assertThat(budgetStatus().get("spent").decimalValue()).isEqualByComparingTo("2500");
    assertThat(budgetStatus().get("status").asText()).isEqualTo("BELOW_LIMIT");
    call(post("/api/budgets"), alice, budget(11, "5000"), 409);
    call(delete("/api/categories/" + food), alice, null, 409);
    call(put("/api/budgets/" + b), bob, budget(11, "6000"), 404);
    call(delete("/api/budgets/" + b), bob, null, 404);
    assertThat(call(get("/api/budgets"), bob, null, 200).size()).isZero();
    call(put("/api/budgets/" + b), alice, budget(11, "6000"), 200);
    call(delete("/api/budgets/" + b), alice, null, 204);
  }

  @Test
  void budgetValidationAndEmptySpending() throws Exception {
    call(post("/api/budgets"), alice, budget(0, "5000"), 400);
    call(post("/api/budgets"), alice, budget(11, "0"), 400);
    call(
        post("/api/budgets"),
        alice,
        Map.of("categoryId", salary, "month", 11, "year", 2026, "limitAmount", 5000),
        400);
    call(post("/api/budgets"), bob, budget(11, "5000"), 404);
    call(post("/api/budgets"), alice, budget(11, "5000"), 201);
    assertThat(budgetStatus().get("spent").decimalValue()).isEqualByComparingTo("0");
    call(get("/api/budgets/status?month=13&year=2026"), alice, null, 400);
    call(get("/api/dashboard/summary?month=0&year=2026"), alice, null, 400);
  }

  @Test
  void aggregateSummaryBreakdownTopAndTwelveMonthTrend() throws Exception {
    expense("1000");
    expense("1500");
    call(post("/api/transactions"), alice, tx(salary, "2000", "Pay", "INCOME", "2026-11-01"), 201);
    JsonNode summary = call(get("/api/dashboard/summary?month=11&year=2026"), alice, null, 200);
    assertThat(summary.get("totalIncome").decimalValue()).isEqualByComparingTo("2000");
    assertThat(summary.get("totalExpenses").decimalValue()).isEqualByComparingTo("2500");
    assertThat(summary.get("netSavings").decimalValue()).isEqualByComparingTo("-500");
    assertThat(
            call(get("/api/dashboard/category-breakdown?month=11&year=2026"), alice, null, 200)
                .get(0)
                .get("total")
                .decimalValue())
        .isEqualByComparingTo("2500");
    JsonNode top =
        call(get("/api/dashboard/top-expenses?month=11&year=2026&limit=1"), alice, null, 200);
    assertThat(top.size()).isEqualTo(1);
    assertThat(top.get(0).get("amount").decimalValue()).isEqualByComparingTo("1500");
    JsonNode trend = call(get("/api/dashboard/monthly-trend?year=2026"), alice, null, 200);
    assertThat(trend.size()).isEqualTo(12);
    assertThat(trend.get(0).get("totalExpenses").decimalValue()).isEqualByComparingTo("0");
    assertThat(trend.get(10).get("netSavings").decimalValue()).isEqualByComparingTo("-500");
    assertThat(
            call(get("/api/dashboard/summary?month=11&year=2026"), bob, null, 200)
                .get("totalExpenses")
                .decimalValue())
        .isEqualByComparingTo("0");
  }

  @Test
  void emptyIncomeOnlyAndExpenseOnlyMonths() throws Exception {
    assertThat(call(get("/api/transactions"), alice, null, 200).get("content").size()).isZero();
    assertThat(
            call(get("/api/dashboard/summary?month=11&year=2026"), alice, null, 200)
                .get("netSavings")
                .decimalValue())
        .isEqualByComparingTo("0");
    call(post("/api/transactions"), alice, tx(salary, "100", "Pay", "INCOME", "2026-10-01"), 201);
    expense("25");
    assertThat(
            call(get("/api/dashboard/summary?month=10&year=2026"), alice, null, 200)
                .get("netSavings")
                .decimalValue())
        .isEqualByComparingTo("100");
    assertThat(
            call(get("/api/dashboard/summary?month=11&year=2026"), alice, null, 200)
                .get("netSavings")
                .decimalValue())
        .isEqualByComparingTo("-25");
  }

  @Test
  void filtersPaginationSortAndLiteralSearch() throws Exception {
    expense("5");
    expense("10");
    call(
        post("/api/transactions"),
        alice,
        tx(food, "20", "100%_meal", "EXPENSE", "2026-11-01"),
        201);
    call(post("/api/transactions"), alice, tx(salary, "50", "Pay", "INCOME", "2026-11-01"), 201);
    JsonNode result =
        call(
            get(
                "/api/transactions?type=EXPENSE&categoryId="
                    + food
                    + "&from=2026-11-01&to=2026-11-30&minAmount=5&maxAmount=20&sort=amount&direction=desc&size=1&page=1"),
            alice,
            null,
            200);
    assertThat(result.get("totalElements").asInt()).isEqualTo(3);
    assertThat(result.get("content").get(0).get("amount").decimalValue())
        .isEqualByComparingTo("10");
    assertThat(
            call(get("/api/transactions").param("keyword", "%_"), alice, null, 200)
                .get("totalElements")
                .asInt())
        .isEqualTo(1);
    assertThat(
            call(get("/api/transactions?sort=transactionDate&direction=asc"), alice, null, 200)
                .get("content")
                .get(0)
                .get("transactionDate")
                .asText())
        .isEqualTo("2026-11-01");
    call(get("/api/transactions?from=2026-11-02&to=2026-11-01"), alice, null, 400);
    call(get("/api/transactions?minAmount=10&maxAmount=1"), alice, null, 400);
    call(get("/api/transactions?sort=passwordHash"), alice, null, 400);
    call(get("/api/transactions?size=101"), alice, null, 400);
    call(get("/api/transactions?categoryId=" + food), bob, null, 404);
  }

  @Test
  void csvExportEscapesAndScopesFilters() throws Exception {
    call(
        post("/api/transactions"),
        alice,
        tx(food, "12.50", "=1,\"x\"\nnext", "EXPENSE", "2026-11-15"),
        201);
    MvcResult pending =
        mvc.perform(
                get("/api/transactions/export?type=EXPENSE")
                    .header("Authorization", "Bearer " + alice))
            .andExpect(request().asyncStarted())
            .andReturn();
    String csv =
        mvc.perform(asyncDispatch(pending))
            .andExpect(status().isOk())
            .andExpect(
                header().string("Content-Disposition", "attachment; filename=transactions.csv"))
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(csv).contains("\"'=1,\"\"x\"\"\nnext\",12.50");
    MvcResult other =
        mvc.perform(get("/api/transactions/export").header("Authorization", "Bearer " + bob))
            .andReturn();
    assertThat(
            mvc.perform(asyncDispatch(other))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString())
        .isEqualTo("transactionDate,type,category,description,amount\r\n");
    call(get("/api/transactions/export?from=2026-11-02&to=2026-11-01"), alice, null, 400);
    call(get("/api/transactions/export?categoryId=" + food), bob, null, 404);
  }

  @Test
  void tokensRequireCorrectSignatureIssuerAndExpiration() throws Exception {
    call(get("/api/transactions"), null, null, 401);
    call(
        get("/api/transactions"),
        alice.substring(0, alice.length() - 10) + "aaaaaaaaaa",
        null,
        401);
    for (String issuer : List.of("expenseflow", "other")) {
      Instant now = Instant.now();
      var claims =
          JwtClaimsSet.builder()
              .issuer(issuer)
              .subject("1")
              .issuedAt(now.minusSeconds(120))
              .expiresAt(issuer.equals("expenseflow") ? now.minusSeconds(60) : now.plusSeconds(120))
              .build();
      String token =
          encoder
              .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
              .getTokenValue();
      call(get("/api/transactions"), token, null, 401);
    }
  }

  @Test
  void databaseConstraintsBlockBypassingServices() {
    String insert =
        "INSERT INTO"
            + " financial_transactions(user_id,category_id,description,amount,type,transaction_date,created_at,updated_at)"
            + " VALUES (?,?, 'test',? ,?,DATE '2026-11-15',now(),now())";
    for (Object[] args :
        List.of(
            new Object[] {1L, food, BigDecimal.ZERO, "EXPENSE"},
            new Object[] {2L, food, BigDecimal.ONE, "EXPENSE"},
            new Object[] {1L, food, BigDecimal.ONE, "INCOME"})) {
      assertThatThrownBy(
              () ->
                  new TransactionTemplate(manager)
                      .execute(
                          s -> {
                            jdbc.update(insert, args);
                            return null;
                          }))
          .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO categories(user_id,name,type,created_at) VALUES (1,' food"
                        + " ','EXPENSE',now())"))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO"
                        + " budgets(user_id,category_id,month,year,limit_amount,created_at,updated_at)"
                        + " VALUES (1,?,13,2026,1,now(),now())",
                    food))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO"
                        + " budgets(user_id,category_id,month,year,limit_amount,created_at,updated_at)"
                        + " VALUES (1,?,11,2026,1,now(),now())",
                    salary))
        .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
  }

  @Test
  void multiStepFailureRollsBackAlreadyFlushedWrites() {
    assertThatThrownBy(() -> rollback.createThenFail())
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("deliberate rollback probe");
    assertThat(
            jdbc.queryForObject(
                "select count(*) from categories where name='Rollback'", Long.class))
        .isZero();
    assertThat(jdbc.queryForObject("select count(*) from financial_transactions", Long.class))
        .isZero();
  }

  @Test
  void failedUpdatePreservesExistingRecord() throws Exception {
    long id = expense("50");
    call(
        put("/api/transactions/" + id),
        alice,
        tx(salary, "999", "Bad", "EXPENSE", "2026-11-15"),
        400);
    assertThat(call(get("/api/transactions/" + id), alice, null, 200).get("amount").decimalValue())
        .isEqualByComparingTo("50");
  }

  @Test
  void swaggerAndHealthAreAvailableWithoutLogin() throws Exception {
    JsonNode spec = call(get("/v3/api-docs"), null, null, 200);
    assertThat(spec.get("paths").has("/api/transactions/export")).isTrue();
    assertThat(spec.get("components").get("securitySchemes").has("bearerAuth")).isTrue();
    mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    call(get("/actuator/health"), null, null, 200);
  }

  @TestConfiguration
  static class RollbackConfig {
    @Bean
    RollbackProbe rollbackProbe(CategoryService c, TransactionService t) {
      return new RollbackProbe(c, t);
    }
  }

  static class RollbackProbe {
    private final CategoryService categories;
    private final TransactionService transactions;

    RollbackProbe(CategoryService c, TransactionService t) {
      categories = c;
      transactions = t;
    }

    @Transactional
    public void createThenFail() {
      long id = categories.create(1L, new CategoryCreate("Rollback", TransactionType.EXPENSE)).id();
      transactions.create(
          1L,
          new TransactionWrite(
              id,
              "Will roll back",
              BigDecimal.ONE,
              TransactionType.EXPENSE,
              LocalDate.of(2026, 11, 1)));
      throw new IllegalStateException("deliberate rollback probe");
    }
  }
}
