package com.vetclinic.notification.service;

import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit test EmailService với JavaMailSender giả, không dựng Spring context
class EmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailService emailService = new EmailService(mailSender);

    @BeforeEach
    void setUp() {
        // Gán tay giá trị frontend-url vì không có Spring
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:3000");
    }

    @Test
    void sendVerificationEmail_buildsCorrectSubjectLinkAndExpiryInHtmlBody() throws Exception {
        // Trả MimeMessage thật để đọc lại header và nội dung
        MimeMessage mimeMessage = new MimeMessage((jakarta.mail.Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        Instant expiresAt = Instant.parse("2026-09-09T00:34:00Z"); // 7 giờ 34 ngày 09/09/2026 giờ Việt Nam

        emailService.sendVerificationEmail("jane@example.com", "Jane", "tok-abc123", expiresAt);

        verify(mailSender).send(mimeMessage);
        // Tự gọi saveChanges để header được ghi trước khi đọc lại
        mimeMessage.saveChanges();
        assertThat(mimeMessage.getSubject()).isEqualTo("Xác thực tài khoản VetClinic");
        assertThat(mimeMessage.getAllRecipients()[0].toString()).isEqualTo("jane@example.com");
        assertThat(mimeMessage.getContentType()).contains("text/html");

        String body = (String) mimeMessage.getContent();
        assertThat(body).contains("Chào Jane,");
        assertThat(body).contains("http://localhost:3000/verify-email?token=tok-abc123");
        assertThat(body).contains("07:34 ngày 09/09/2026");
    }

    @Test
    void sendVerificationEmail_usesConfiguredFrontendUrl_notHardcoded() throws Exception {
        ReflectionTestUtils.setField(emailService, "frontendUrl", "https://vetclinic.example.com");
        MimeMessage mimeMessage = new MimeMessage((jakarta.mail.Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendVerificationEmail("jane@example.com", "Jane", "tok-xyz",
                Instant.now().plus(1, ChronoUnit.DAYS));

        String body = (String) mimeMessage.getContent();
        assertThat(body).contains("https://vetclinic.example.com/verify-email?token=tok-xyz");
    }

    @Test
    void sendPasswordResetEmail_buildsSubjectLinkAndExpiry() throws Exception {
        MimeMessage mimeMessage = new MimeMessage((jakarta.mail.Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendPasswordResetEmail("jane@example.com", "Jane", "reset-abc",
                Instant.parse("2026-09-09T00:34:00Z")); // 7 giờ 34 ngày 09/09/2026 giờ Việt Nam

        verify(mailSender).send(mimeMessage);
        mimeMessage.saveChanges();
        assertThat(mimeMessage.getSubject()).isEqualTo("Đặt lại mật khẩu VetClinic");
        assertThat(mimeMessage.getAllRecipients()[0].toString()).isEqualTo("jane@example.com");

        String body = (String) mimeMessage.getContent();
        assertThat(body).contains("http://localhost:3000/reset-password?token=reset-abc");
        assertThat(body).contains("1 giờ");
        assertThat(body).contains("07:34 ngày 09/09/2026");
        assertThat(body).contains("bỏ qua email");
    }

    @Test
    void sendPasswordResetEmail_escapesFirstName() throws Exception {
        MimeMessage mimeMessage = new MimeMessage((jakarta.mail.Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendPasswordResetEmail("jane@example.com", "<script>x</script>", "tok",
                Instant.now().plus(1, ChronoUnit.HOURS));

        String body = (String) mimeMessage.getContent();
        assertThat(body).doesNotContain("<script>");
        assertThat(body).contains("&lt;script&gt;");
    }
}
