package com.intelliflow.service;

import com.intelliflow.config.TokenService;
import com.intelliflow.dto.AuthRequest;
import com.intelliflow.entity.User;
import com.intelliflow.exception.AuthFailedException;
import com.intelliflow.exception.InvalidRequestException;
import com.intelliflow.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Email-domain rule for register and login (no Spring context, no database).
 * Run with:  mvn test
 */
class AuthServiceTests {

    private static final String DOMAINS = "gmail.com, Outlook.com, yahoo.com";

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);   // low cost: fast tests
    private final TokenService tokens = new TokenService("test-secret-test-secret-test-secret-123", 1);
    private final AuthService auth = new AuthService(users, encoder, tokens, DOMAINS);

    private User existing(String email, String rawPassword) {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", 7L);
        u.setName("Manoj");
        u.setEmail(email);
        u.setPassword(encoder.encode(rawPassword));
        return u;
    }

    @Test
    void registerRejectsFakeDomain() {
        InvalidRequestException e = assertThrows(InvalidRequestException.class,
                () -> auth.register(new AuthRequest("Manoj", "manojbhat488@mail.com", "secret123")));
        assertEquals(AuthService.EMAIL_PROVIDER_MESSAGE, e.getMessage());
        verify(users, never()).save(any());
    }

    @Test
    void loginRejectsFakeDomainEvenIfAccountExists() {
        // An account created before the rule existed must not be able to log in either.
        when(users.findByEmail("manojbhat488@mail.com"))
                .thenReturn(Optional.of(existing("manojbhat488@mail.com", "secret123")));
        AuthFailedException e = assertThrows(AuthFailedException.class,
                () -> auth.login(new AuthRequest(null, "manojbhat488@mail.com", "secret123")));
        assertEquals(AuthService.EMAIL_PROVIDER_MESSAGE, e.getMessage());
    }

    @Test
    void loginWorksForAllowedProvider() {
        when(users.findByEmail("manojbhat488@gmail.com"))
                .thenReturn(Optional.of(existing("manojbhat488@gmail.com", "secret123")));
        assertNotNull(auth.login(new AuthRequest(null, " ManojBhat488@Gmail.com ", "secret123")).token());
    }

    @Test
    void registerWorksForAllowedProviderAndCollegeEmail() {
        when(users.existsByEmail(anyString())).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 1L);
            return u;
        });
        assertNotNull(auth.register(new AuthRequest("Manoj", "manoj@outlook.com", "secret123")).token());
        assertNotNull(auth.register(new AuthRequest("Manoj", "1jb25mc026@sjbit.edu.in", "secret123")).token());
    }

    @Test
    void domainRules() {
        assertTrue(auth.isAllowedDomain("a@gmail.com"));
        assertTrue(auth.isAllowedDomain("a@outlook.com"));          // list is case-insensitive
        assertTrue(auth.isAllowedDomain("a@iisc.ac.in"));
        assertTrue(auth.isAllowedDomain("a@mit.edu"));
        assertFalse(auth.isAllowedDomain("a@mail.com"));
        assertFalse(auth.isAllowedDomain("a@gmail.co"));
        assertFalse(auth.isAllowedDomain("a@notgmail.com"));
        assertFalse(auth.isAllowedDomain("a@gmail.com.evil.io"));
    }

    @Test
    void starDisablesTheRule() {
        AuthService open = new AuthService(users, encoder, tokens, "*");
        assertTrue(open.isAllowedDomain("a@mail.com"));
    }
}
