package com.expenseflow.config;

import com.expenseflow.exception.ApiError;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.*;
import java.util.*;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;

@Configuration
public class OpenApiConfig {
  @Bean
  OpenApiCustomizer errorContracts() {
    return api -> {
      ModelConverters.getInstance().read(ApiError.class).forEach(api.getComponents()::addSchemas);
      api.getPaths()
          .forEach(
              (path, item) ->
                  item.readOperations()
                      .forEach(
                          operation -> {
                            if (path.startsWith("/api/auth/")) operation.setSecurity(List.of());
                            Map<String, String> errors = new LinkedHashMap<>();
                            errors.put(
                                "400",
                                "Request validation, parsing, filter or business-rule failure");
                            errors.put(
                                "401",
                                "Missing, invalid or expired authentication; invalid login"
                                    + " credentials");
                            errors.put("403", "Authenticated request denied");
                            errors.put("404", "Resource not found or not owned by caller");
                            errors.put("409", "Duplicate or referenced resource conflict");
                            errors.put("500", "Unexpected internal failure");
                            errors.forEach(
                                (status, description) -> {
                                  if (!operation.getResponses().containsKey(status))
                                    operation
                                        .getResponses()
                                        .addApiResponse(
                                            status,
                                            new ApiResponse()
                                                .description(description)
                                                .content(
                                                    new Content()
                                                        .addMediaType(
                                                            "application/json",
                                                            new MediaType()
                                                                .schema(
                                                                    new Schema<>()
                                                                        .$ref(
                                                                            "#/components/schemas/ApiError")))));
                                });
                          }));
    };
  }

  @Bean
  OpenAPI openAPI() {
    return new OpenAPI()
        .info(
            new Info()
                .title("ExpenseFlow API")
                .version("1.0.0")
                .description(
                    "Personal expense and budget API. Amounts use one user-chosen currency. See"
                        + " docs/API_GUIDE.md for examples and errors."))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
        .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
  }
}
