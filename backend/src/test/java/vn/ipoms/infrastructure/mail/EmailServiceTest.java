package vn.ipoms.infrastructure.mail;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Notification mail must never break a business flow, also where the host blocks SMTP. */
class EmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void disabledMailIsLoggedAndNotSent() {
        EmailService service = new EmailService(mailSender, "no-reply@ipoms.vn", false);

        assertThat(service.sendAndReport("cs@ipoms.vn", "Subject", "Body", false)).isFalse();
        verifyNoInteractions(mailSender);
    }

    @Test
    void enabledMailIsSent() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        EmailService service = new EmailService(mailSender, "no-reply@ipoms.vn", true);

        assertThat(service.sendAndReport("cs@ipoms.vn", "Subject", "Body", false)).isTrue();
        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    void smtpFailureReturnsFalseWithoutThrowing() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        doThrow(new MailSendException("connect timed out")).when(mailSender).send(any(MimeMessage.class));
        EmailService service = new EmailService(mailSender, "no-reply@ipoms.vn", true);

        assertThat(service.sendAndReport("cs@ipoms.vn", "Subject", "Body", false)).isFalse();
    }
}
