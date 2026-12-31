package com.citizenconnect.backend.controller;

import com.citizenconnect.backend.dto.admin.UpdateUserRoleRequest;
import com.citizenconnect.backend.dto.admin.UpdateUserStatusRequest;
import com.citizenconnect.backend.entity.AppUser;
import com.citizenconnect.backend.entity.Role;
import com.citizenconnect.backend.entity.UserStatus;
import com.citizenconnect.backend.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;

    @Value("${app.admin.email}")
    private String adminEmail;

    @GetMapping("/users")
    public List<AppUser> getUsers() {
        return userRepository.findAllOrderByCreatedAtDesc();
    }

    @PatchMapping("/users/{userId}/status")
    public AppUser updateUserStatus(@PathVariable Long userId,
                                    @Valid @RequestBody UpdateUserStatusRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        if (isAdminEmail(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot change admin status.");
        }

        user.setStatus(toUserStatus(request.status()));
        return userRepository.save(user);
    }

    @PatchMapping("/users/{userId}/role")
    public AppUser updateUserRole(@PathVariable Long userId,
                                  @Valid @RequestBody UpdateUserRoleRequest request) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        if (isAdminEmail(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot change admin role.");
        }

        user.setRole(toRole(request.role()));
        return userRepository.save(user);
    }

    private UserStatus toUserStatus(String status) {
        return switch (status.toLowerCase()) {
            case "active" -> UserStatus.ACTIVE;
            case "suspended" -> UserStatus.SUSPENDED;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid user status.");
        };
    }

    private Role toRole(String role) {
        return switch (role.toLowerCase()) {
            case "citizen" -> Role.CITIZEN;
            case "politician" -> Role.POLITICIAN;
            case "moderator" -> Role.MODERATOR;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role.");
        };
    }

    private boolean isAdminEmail(String email) {
        return email != null && email.trim().equalsIgnoreCase(adminEmail);
    }
}
