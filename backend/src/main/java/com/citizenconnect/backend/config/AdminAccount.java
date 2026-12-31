package com.citizenconnect.backend.config;

import com.citizenconnect.backend.entity.AppUser;
import com.citizenconnect.backend.entity.Role;
import com.citizenconnect.backend.entity.UserStatus;
import com.citizenconnect.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Creates the admin account at the first start, if APP_ADMIN_PASSWORD is set. */
@Component
@RequiredArgsConstructor
public class AdminAccount implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank() || userRepository.findByEmailIgnoreCase(email).isPresent()) {
            return;
        }
        userRepository.save(AppUser.builder()
                .name("Admin")
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .onboardingCompleted(false)
                .createdAt(LocalDateTime.now())
                .build());
    }
}
