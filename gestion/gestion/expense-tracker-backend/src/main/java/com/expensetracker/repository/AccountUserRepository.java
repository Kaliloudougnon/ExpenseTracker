package com.expensetracker.repository;

import com.expensetracker.entities.AccountUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountUserRepository extends JpaRepository<AccountUser, Long> {
    Optional<AccountUser> findByEmail(String email);
    boolean existsByEmail(String email);
    java.util.List<AccountUser> findAllByRoleAndEnabledFalse(String role);
}
