package vn.ipoms.exception;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** MSG-SL-59 (Report 3 V.2) is the message of evidence sent to a request that no longer waits for it. */
class PaymentEvidenceMessageTest {

    @Test
    void evidenceNotAcceptedUsesMsgSl59WithCodeAndStatus() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");

        ErrorCode code = ErrorCode.PAYMENT_EVIDENCE_NOT_ACCEPTED;
        String message = source.getMessage(code.getCode(), new Object[]{"PR-2611-0007", "CONFIRMED"}, Locale.ROOT);

        assertThat(code.getCode()).isEqualTo("MSG-SL-59");
        assertThat(message).isEqualTo(
                "Evidence can no longer be submitted for payment request PR-2611-0007 because its status is CONFIRMED.");
    }
}
