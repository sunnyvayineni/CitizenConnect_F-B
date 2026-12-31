package com.citizenconnect.backend.controller;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.citizenconnect.backend.dto.auth.AuthResponse;
import com.citizenconnect.backend.dto.auth.CompleteOnboardingRequest;
import com.citizenconnect.backend.dto.auth.GoogleAuthRequest;
import com.citizenconnect.backend.dto.auth.LoginRequest;
import com.citizenconnect.backend.dto.auth.RegisterRequest;
import com.citizenconnect.backend.entity.AppUser;
import com.citizenconnect.backend.entity.Role;
import com.citizenconnect.backend.entity.UserStatus;
import com.citizenconnect.backend.repository.UserRepository;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final Duration SESSION_LENGTH = Duration.ofHours(12);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    @Value("${app.google.client-id:}")
    private String googleClientId;

    @Value("${app.admin.email}")
    private String adminEmail;

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        // Anyone can type an address here, so the admin account must prove its own
        if (isAdminEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This address cannot be registered here.");
        }
        userRepository.findByEmailIgnoreCase(request.email()).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered.");
        });

        AppUser user = userRepository.save(AppUser.builder()
                .name(request.name())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(Role.CITIZEN)
                .status(UserStatus.ACTIVE)
                .onboardingCompleted(false)
                .createdAt(LocalDateTime.now())
                .build());

        return toAuthResponse(user);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }

        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended.");
        }

        return toAuthResponse(user);
    }

    @PostMapping("/google")
    public AuthResponse googleLogin(@Valid @RequestBody GoogleAuthRequest request) {
        if (googleClientId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not set up.");
        }
        GoogleTokenInfo tokenInfo = verifyGoogleToken(request.idToken());
        if (tokenInfo == null || tokenInfo.email() == null || tokenInfo.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google token.");
        }
        if (!googleClientId.equals(tokenInfo.aud())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google token audience mismatch.");
        }
        if (!"true".equalsIgnoreCase(tokenInfo.emailVerified())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google email is not verified.");
        }

        AppUser user = userRepository.findByEmailIgnoreCase(tokenInfo.email())
                .map(existing -> {
                    if (existing.getStatus() == UserStatus.SUSPENDED) {
                        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is suspended.");
                    }
                    if (isAdminEmail(existing.getEmail()) && existing.getRole() != Role.ADMIN) {
                        existing.setRole(Role.ADMIN);
                        return userRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> userRepository.save(AppUser.builder()
                        .name(resolveName(tokenInfo))
                        .email(tokenInfo.email())
                        .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                        .role(resolveRoleByEmail(tokenInfo.email()))
                        .status(UserStatus.ACTIVE)
                        .onboardingCompleted(false)
                        .createdAt(LocalDateTime.now())
                        .build()));

        return toAuthResponse(user);
    }

    @PostMapping("/onboarding")
    public AuthResponse completeOnboarding(@AuthenticationPrincipal AppUser user,
                                           @Valid @RequestBody CompleteOnboardingRequest request) {
        user.setName(request.name().trim());
        user.setPhoneNumber(request.phoneNumber().trim());
        user.setOnboardingCompleted(true);

        return toAuthResponse(userRepository.save(user));
    }

    private GoogleTokenInfo verifyGoogleToken(String idToken) {
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + idToken;
        try {
            RestTemplate restTemplate = new RestTemplate();
            return restTemplate.getForObject(url, GoogleTokenInfo.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google token.");
        }
    }

    private String resolveName(GoogleTokenInfo tokenInfo) {
        if (tokenInfo.name() != null && !tokenInfo.name().isBlank()) {
            return tokenInfo.name();
        }
        String email = tokenInfo.email();
        if (email == null || email.isBlank()) {
            return "Google User";
        }
        int atIndex = email.indexOf('@');
        return atIndex > 0 ? email.substring(0, atIndex) : email;
    }

    private AuthResponse toAuthResponse(AppUser user) {
        return new AuthResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhoneNumber(),
                fromRole(user.getRole()),
                user.getStatus().name().toLowerCase(),
                user.isOnboardingCompleted(),
                newToken(user)
        );
    }

    private String newToken(AppUser user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(SESSION_LENGTH))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private Role resolveRoleByEmail(String email) {
        return isAdminEmail(email) ? Role.ADMIN : Role.CITIZEN;
    }

    private boolean isAdminEmail(String email) {
        return email != null && email.trim().equalsIgnoreCase(adminEmail);
    }

    private String fromRole(Role role) {
        return role.name().toLowerCase();
    }

    private record GoogleTokenInfo(
            String aud,
            String email,
            String name,
            @JsonProperty("email_verified") String emailVerified
    ) {
    }
}
