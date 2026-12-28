package vn.ipoms.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Swagger UI: /swagger-ui.html — click "Authorize" and paste the JWT (without "Bearer ").
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI ipomsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("IPOMS API")
                        .description("Integrated Production Process and Operations Management System")
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
    }

    /**
     * Shows the endpoint's {@code @PreAuthorize} rule in its description, read from the code so it cannot drift.
     * As in Spring Security, a rule on the method replaces the rule on the class. A description that already
     * has an Access line is left alone (paths shared by several handlers with different rules).
     */
    @Bean
    public OperationCustomizer accessRuleCustomizer() {
        return (operation, handlerMethod) -> {
            if ((operation.getSecurity() != null && operation.getSecurity().isEmpty())
                    || (operation.getDescription() != null && operation.getDescription().contains("**Access:**"))) {
                return operation;
            }
            PreAuthorize rule = AnnotatedElementUtils.findMergedAnnotation(
                    handlerMethod.getMethod(), PreAuthorize.class);
            if (rule == null) {
                rule = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), PreAuthorize.class);
            }
            String access = "**Access:** " + (rule == null ? "any signed-in user" : "`" + rule.value() + "`");
            String description = operation.getDescription();
            operation.setDescription(description == null || description.isBlank()
                    ? access : description + "\n\n" + access);
            return operation;
        };
    }
}
