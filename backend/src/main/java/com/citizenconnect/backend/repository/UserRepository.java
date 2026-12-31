package com.citizenconnect.backend.repository;

import com.citizenconnect.backend.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);

    @Query(value = "SELECT * FROM users ORDER BY created_at DESC", nativeQuery = true)
    List<AppUser> findAllOrderByCreatedAtDesc();
}
