package com.phonestore.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.PasswordResetToken;
import com.phonestore.auth.model.UserRole;
import com.phonestore.auth.repository.AccountUserRepository;
import com.phonestore.auth.repository.PasswordResetTokenRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private AccountUserRepository accountUserRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JavaMailSender mailSender;

    @Test
    void resetRequestDoesNotRevealWhetherEmailExists() {
        when(accountUserRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());
        PasswordResetService service = service();

        String message = service.requestReset(" UNKNOWN@example.com ");

        assertEquals("Nếu email có tài khoản, hướng dẫn đặt lại mật khẩu sẽ được gửi.", message);
        verifyNoInteractions(passwordResetTokenRepository, mailSender, passwordEncoder);
    }

    @Test
    void resetRequestStoresOnlyTokenHashAndEmailsSingleUseLink() {
        AccountUser user = new AccountUser("Test User", "user@example.com", "old-hash", UserRole.CUSTOMER);
        when(accountUserRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        PasswordResetService service = service();

        service.requestReset(" USER@EXAMPLE.COM ");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        String body = mailCaptor.getValue().getText();
        Matcher tokenMatcher = Pattern.compile("token=([^\\s]+)").matcher(body);
        assertTrue(tokenMatcher.find());
        String rawToken = tokenMatcher.group(1);
        assertEquals(64, tokenCaptor.getValue().getTokenHash().length());
        assertNotEquals(rawToken, tokenCaptor.getValue().getTokenHash());
        assertTrue(body.contains("http://localhost:5173/reset-password?token="));
    }

    @Test
    void validTokenChangesPasswordAndInvalidatesResetTokens() throws Exception {
        String rawToken = "one-time-reset-token";
        String tokenHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        AccountUser user = new AccountUser("Test User", "user@example.com", "old-hash", UserRole.CUSTOMER);
        PasswordResetToken resetToken = new PasswordResetToken(user, tokenHash, Instant.now().plusSeconds(600));
        when(passwordResetTokenRepository.findByTokenHashForUpdate(tokenHash)).thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("new-secure-password")).thenReturn("new-bcrypt-hash");

        service().resetPassword(rawToken, "new-secure-password");

        assertEquals("new-bcrypt-hash", user.getPasswordHash());
        verify(passwordResetTokenRepository).deleteAllByUser_Id(user.getId());
    }

    @Test
    void expiredTokenCannotChangePassword() throws Exception {
        String rawToken = "expired-reset-token";
        String tokenHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        AccountUser user = new AccountUser("Test User", "user@example.com", "old-hash", UserRole.CUSTOMER);
        PasswordResetToken resetToken = new PasswordResetToken(user, tokenHash, Instant.now().minusSeconds(1));
        when(passwordResetTokenRepository.findByTokenHashForUpdate(tokenHash)).thenReturn(Optional.of(resetToken));

        assertThrows(ResponseStatusException.class, () -> service().resetPassword(rawToken, "new-secure-password"));

        verify(passwordEncoder, never()).encode(any());
        verify(passwordResetTokenRepository, never()).deleteAllByUser_Id(any());
    }

    private PasswordResetService service() {
        return new PasswordResetService(
                accountUserRepository,
                passwordResetTokenRepository,
                passwordEncoder,
                mailSender,
                "http://localhost:5173",
                "noreply@example.com");
    }
}
