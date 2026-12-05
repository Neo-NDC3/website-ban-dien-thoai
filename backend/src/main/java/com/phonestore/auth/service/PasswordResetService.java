package com.phonestore.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.PasswordResetToken;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.auth.repository.PasswordResetTokenRepository;

@Service
public class PasswordResetService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final String REQUEST_MESSAGE =
            "Nếu email có tài khoản, hướng dẫn đặt lại mật khẩu sẽ được gửi.";
    private static final String INVALID_TOKEN_MESSAGE =
            "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.";

    private final AccountUserRepository accountUserRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String frontendBaseUrl;
    private final String fromAddress;

    public PasswordResetService(
            AccountUserRepository accountUserRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            @Value("${app.password-reset.frontend-base-url:http://localhost:5173}") String frontendBaseUrl,
            @Value("${app.mail.from:noreply@phonestore.local}") String fromAddress) {
        this.accountUserRepository = accountUserRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
        this.fromAddress = fromAddress;
    }

    @Transactional
    public String requestReset(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        accountUserRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(AccountUser::isActive)
                .ifPresent(this::createAndSendResetLink);
        return REQUEST_MESSAGE;
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        String tokenHash = hashToken(token.trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashForUpdate(tokenHash)
                .filter(value -> value.getExpiresAt().isAfter(Instant.now()))
                .filter(value -> value.getUser().isActive())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_TOKEN_MESSAGE));

        AccountUser user = resetToken.getUser();
        user.updatePasswordHash(passwordEncoder.encode(newPassword));
        passwordResetTokenRepository.deleteAllByUser_Id(user.getId());
    }

    private void createAndSendResetLink(AccountUser user) {
        byte[] randomToken = new byte[32];
        secureRandom.nextBytes(randomToken);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomToken);

        passwordResetTokenRepository.deleteAllByUser_Id(user.getId());
        passwordResetTokenRepository.save(new PasswordResetToken(
                user, hashToken(rawToken), Instant.now().plus(TOKEN_LIFETIME)));

        String resetUrl = UriComponentsBuilder.fromUriString(frontendBaseUrl)
                .path("/reset-password")
                .queryParam("token", rawToken)
                .build()
                .toUriString();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(user.getEmail());
        message.setSubject("Đặt lại mật khẩu PhoneStore");
        message.setText("""
                Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản PhoneStore của bạn.

                Mở liên kết sau trong vòng 15 phút để tạo mật khẩu mới:
                %s

                Nếu bạn không yêu cầu thay đổi mật khẩu, hãy bỏ qua email này.
                """.formatted(resetUrl));

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            LOGGER.error("Unable to deliver password reset email for user id {}", user.getId(), exception);
        }
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
