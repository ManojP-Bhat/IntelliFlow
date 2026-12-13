package com.intelliflow.service;

import com.intelliflow.config.TokenService;
import com.intelliflow.dto.AuthRequest;
import com.intelliflow.dto.AuthResponse;
import com.intelliflow.entity.User;
import com.intelliflow.exception.AuthFailedException;
import com.intelliflow.exception.InvalidRequestException;
import com.intelliflow.exception.ResourceNotFoundException;
import com.intelliflow.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** College / university addresses are always accepted (e.g. name@sjbit.edu.in). */
    private static final String[] ACADEMIC_SUFFIXES = {".edu", ".edu.in", ".ac.in"};

    static final String EMAIL_PROVIDER_MESSAGE =
            "Please use a real email provider such as Gmail, Outlook or Yahoo, or your college email.";

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    /** Email domains that may register and log in. Empty set = any well-formed address is accepted. */
    private final Set<String> allowedDomains;

    public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens,
                       @Value("${intelliflow.auth.allowed-email-domains:*}") String allowedDomains) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
        this.allowedDomains = parseDomains(allowedDomains);
    }

    public AuthResponse register(AuthRequest req) {
        if (req == null) throw new InvalidRequestException("Invalid request.");
        String name = req.name() == null ? "" : req.name().trim();
        String email = normalize(req.email());
        String password = req.password() == null ? "" : req.password();

        if (name.isEmpty()) throw new InvalidRequestException("Name is required.");
        if (name.length() > 100) throw new InvalidRequestException("Name is too long (max 100 characters).");
        if (!EMAIL.matcher(email).matches()) throw new InvalidRequestException("Please enter a valid email address.");
        if (!isAllowedDomain(email)) throw new InvalidRequestException(EMAIL_PROVIDER_MESSAGE);
        if (password.length() < 6) throw new InvalidRequestException("Password must be at least 6 characters.");
        if (password.length() > 72) throw new InvalidRequestException("Password is too long (max 72 characters).");
        if (users.existsByEmail(email)) throw new InvalidRequestException("This email is already registered. Please log in.");

        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword(encoder.encode(password));          // BCrypt hash - the real password is never stored
        u = users.save(u);
        return new AuthResponse(u.getId(), u.getName(), u.getEmail(), tokens.create(u.getId()));
    }

    public AuthResponse login(AuthRequest req) {
        if (req == null) throw new InvalidRequestException("Invalid request.");
        String email = normalize(req.email());
        String password = req.password() == null ? "" : req.password();
        // Also blocks accounts that were created with a fake domain before this rule existed.
        if (!isAllowedDomain(email)) throw new AuthFailedException(EMAIL_PROVIDER_MESSAGE);
        User u = users.findByEmail(email).orElseThrow(() -> new AuthFailedException("Invalid email or password."));
        if (!encoder.matches(password, u.getPassword())) throw new AuthFailedException("Invalid email or password.");
        return new AuthResponse(u.getId(), u.getName(), u.getEmail(), tokens.create(u.getId()));
    }

    public AuthResponse me(Long userId) {
        User u = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return new AuthResponse(u.getId(), u.getName(), u.getEmail(), null);
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    /** True if the part after '@' is an allowed provider or an academic domain (or if no list is configured). */
    boolean isAllowedDomain(String email) {
        if (allowedDomains.isEmpty()) return true;
        int at = email.lastIndexOf('@');
        if (at < 0) return false;
        String domain = email.substring(at + 1);
        if (allowedDomains.contains(domain)) return true;
        for (String suffix : ACADEMIC_SUFFIXES) {
            if (domain.endsWith(suffix)) return true;
        }
        return false;
    }

    /** "gmail.com, Outlook.com" -> {gmail.com, outlook.com}; "*" or blank -> empty set (no restriction). */
    static Set<String> parseDomains(String list) {
        if (list == null || list.isBlank() || list.trim().equals("*")) return Set.of();
        return Arrays.stream(list.split(","))
                .map(s -> s.trim().toLowerCase())
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
