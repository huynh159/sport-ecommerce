package com.smart.sport.integration;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Co BREVO_API_KEY thi gui qua HTTP (goi free cua Render chan cong SMTP),
 * khong thi dung SMTP (bien moi truong SMTP_* hoac EMAIL_*).
 */
@Service
public class EmailService {

    public enum OtpPurpose {
        REGISTER("S-Mart - Mã OTP xác minh đăng ký", "xác minh tài khoản"),
        RESET_PASSWORD("S-Mart - Mã OTP đặt lại mật khẩu", "đặt lại mật khẩu");

        private final String subject;
        private final String action;

        OtpPurpose(String subject, String action) {
            this.subject = subject;
            this.action = action;
        }
    }

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String TIMEOUT_MS = "15000";

    private final Environment env;
    private final RestClient brevo;

    public EmailService(Environment env) {
        this.env = env;
        this.brevo = HttpClients.create(env.getProperty("BREVO_URL", "https://api.brevo.com"));
    }

    public void sendOtp(String to, String otp, OtpPurpose purpose) {
        String brevoKey = first("BREVO_API_KEY");
        if (brevoKey != null) {
            sendByBrevo(brevoKey, to, otp, purpose);
            return;
        }
        String host = first("SMTP_HOST", "EMAIL_HOST");
        String user = first("SMTP_USER", "EMAIL_HOST_USER");
        String password = first("SMTP_PASS", "EMAIL_HOST_PASSWORD");
        if (host == null || user == null || password == null) {
            if (!env.getProperty("app.log-otp", Boolean.class, false)) {
                throw new IllegalStateException("Chua cau hinh BREVO_API_KEY hoac SMTP nen khong gui duoc OTP");
            }
            log.warn("SMTP chua duoc cau hinh. OTP cho {}: {}", to, otp);
            return;
        }

        JavaMailSenderImpl sender = createSender(host, user, password);
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            String from = first("SMTP_FROM", "DEFAULT_FROM_EMAIL");
            helper.setFrom(from == null ? user : from);
            helper.setTo(to);
            helper.setSubject(purpose.subject);
            helper.setText(text(otp, purpose), html(otp, purpose));
            sender.send(message);
        } catch (MessagingException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private void sendByBrevo(String apiKey, String to, String otp, OtpPurpose purpose) {
        String sender = first("BREVO_SENDER_EMAIL");
        if (sender == null) {
            throw new IllegalStateException("BREVO_SENDER_EMAIL chua duoc cau hinh");
        }
        brevo.post()
                .uri("/v3/smtp/email")
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "sender", Map.of("name", "S-Mart Sport Shop", "email", sender),
                        "to", List.of(Map.of("email", to)),
                        "subject", purpose.subject,
                        "textContent", text(otp, purpose),
                        "htmlContent", html(otp, purpose)))
                .retrieve()
                .toBodilessEntity();
    }

    private JavaMailSenderImpl createSender(String host, String user, String password) {
        String portValue = first("SMTP_PORT", "EMAIL_PORT");
        int port = portValue == null ? 587 : Integer.parseInt(portValue);

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(user);
        sender.setPassword(password);
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", String.valueOf(isSecure(port)));
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.connectiontimeout", TIMEOUT_MS);
        props.put("mail.smtp.timeout", TIMEOUT_MS);
        props.put("mail.smtp.writetimeout", TIMEOUT_MS);
        return sender;
    }

    private boolean isSecure(int port) {
        String secure = first("SMTP_SECURE");
        if (secure != null) {
            return secure.equalsIgnoreCase("true");
        }
        return first("EMAIL_USE_TLS") == null && port == 465;
    }

    private String first(String... names) {
        for (String name : names) {
            String value = env.getProperty(name);
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return null;
    }

    private static String text(String otp, OtpPurpose purpose) {
        return "Mã OTP của bạn để %s là: %s. Mã có hiệu lực trong 10 phút.".formatted(purpose.action, otp);
    }

    private static String html(String otp, OtpPurpose purpose) {
        return """
                <div style="font-family: Arial, sans-serif; line-height: 1.6; color: #111827;">
                    <h2>S-Mart Sport Shop</h2>
                    <p>Mã OTP của bạn để %s:</p>
                    <p style="font-size: 28px; font-weight: 700; letter-spacing: 4px;">%s</p>
                    <p>Mã có hiệu lực trong 10 phút. Vui lòng không chia sẻ mã này với người khác.</p>
                </div>
                """.formatted(purpose.action, otp);
    }
}
