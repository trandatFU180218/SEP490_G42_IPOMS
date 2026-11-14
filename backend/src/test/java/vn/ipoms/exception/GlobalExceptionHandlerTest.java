package vn.ipoms.exception;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.MessageSource;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Locale;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that error messages are resolved from messages.properties through the
 * MessageSource that Spring Boot auto-configures.
 */
class GlobalExceptionHandlerTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MessageSourceAutoConfiguration.class));

    private void withHandler(Consumer<GlobalExceptionHandler> assertions) {
        runner.run(ctx -> assertions.accept(new GlobalExceptionHandler(ctx.getBean(MessageSource.class))));
    }

    private static ErrorResponse handle(GlobalExceptionHandler handler, AppException ex) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/test");
        ResponseEntity<ErrorResponse> response = handler.handleAppException(ex, request);
        assertThat(response.getStatusCode()).isEqualTo(ex.getErrorCode().getStatus());
        ErrorResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getCode()).isEqualTo(ex.getErrorCode().name());
        assertThat(body.getPath()).isEqualTo("/api/v1/test");
        return body;
    }

    @Test
    void everyErrorCodeHasMessageInProperties() {
        runner.run(ctx -> {
            MessageSource messageSource = ctx.getBean(MessageSource.class);
            for (ErrorCode code : ErrorCode.values()) {
                String message = messageSource.getMessage(code.getCode(), null, null, Locale.getDefault());
                assertThat(message).as("message for %s (%s)", code, code.getCode()).isNotBlank();
            }
        });
    }

    @Test
    void duplicateResourceFillsFieldAndValue() {
        withHandler(handler -> {
            ErrorResponse body = handle(handler, new DuplicateResourceException("Username", "admin"));
            assertThat(body.getMessage()).isEqualTo("Username “admin” already exists.");
        });
    }

    @Test
    void multiLineMessageWithArgumentIsJoined() {
        withHandler(handler -> {
            ErrorResponse body = handle(handler,
                    new AppException(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED, 65));
            assertThat(body.getMessage()).isEqualTo(
                    "The discount exceeds 65%. Please enter a reason; "
                            + "the order will be sent to the Director for approval.");
        });
    }

    @Test
    void singleQuoteKeptInMessageWithoutArguments() {
        withHandler(handler -> {
            ErrorResponse body = handle(handler,
                    new AppException(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED));
            assertThat(body.getMessage()).isEqualTo(
                    "With this order the dealer's credit used reaches the credit limit. "
                            + "The order will be put on hold until the Accountant or the Director approves it. "
                            + "Continue?");
        });
    }

    @Test
    void notFoundUsesSrsMessage() {
        withHandler(handler -> {
            ErrorResponse body = handle(handler, new ResourceNotFoundException());
            assertThat(body.getMessage())
                    .isEqualTo("The record does not exist or you do not have access to it.");
        });
    }

    @Test
    void technicalCodeUsesTechnicalMessage() {
        withHandler(handler -> {
            ErrorResponse body = handle(handler,
                    new AppException(ErrorCode.FILE_STORAGE_ERROR, new RuntimeException("disk full")));
            assertThat(body.getMessage()).isEqualTo("File storage error.");
        });
    }
}
