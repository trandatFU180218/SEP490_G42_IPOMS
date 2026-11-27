package vn.ipoms.infrastructure.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final boolean enabled;

    public EmailService(JavaMailSender mailSender,
                        @Value("${app.mail.from}") String from,
                        @Value("${app.mail.enabled:true}") boolean enabled) {
        this.mailSender = mailSender;
        this.from = from;
        this.enabled = enabled;
    }

    /** Sends asynchronously; failures are logged and never break the calling business flow. */
    @Async
    public void send(String to, String subject, String body, boolean html) {
        sendAndReport(to, subject, body, html);
    }

    /**
     * Returns whether the mail server accepted the message for sending. With app.mail.enabled=false (hosts that
     * block SMTP, e.g. Railway Hobby/Trial) nothing is sent: the message is logged and false is returned.
     */
    public boolean sendAndReport(String to, String subject, String body, boolean html) {
        if (!enabled) {
            log.info("Mail disabled (app.mail.enabled=false); not sent to {} with subject '{}'", to, subject);
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, html);
            mailSender.send(message);
            return true;
        } catch (MessagingException | MailException exception) {
            log.error("Failed to send email to {} with subject '{}'", to, subject, exception);
            return false;
        }
    }
}
