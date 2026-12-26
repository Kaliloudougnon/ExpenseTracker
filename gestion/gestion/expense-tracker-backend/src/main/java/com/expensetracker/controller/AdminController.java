package com.expensetracker.controller;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.model.AdminUserData;
import com.expensetracker.repository.AccountUserRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
public class AdminController {
    private final AccountUserRepository users;

    public AdminController(AccountUserRepository users) {
        this.users = users;
    }

    @GetMapping("/pending")
    @Transactional(readOnly = true)
    public List<AdminUserData> pendingUsers() {
        return users.findAllByRoleAndEnabledFalse("USER").stream()
                .map(this::toData)
                .toList();
    }

    @PostMapping("/{id}/approve")
    @Transactional
    public AdminUserData approve(@PathVariable Long id) {
        AccountUser user = users.findById(id)
                .filter(account -> "USER".equals(account.getRole()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        user.approve();
        AccountUser approvedUser = users.save(user);
        // Notification temporarily disabled: RegistrationNotificationService.notifyUserApproved(approvedUser);
        return toData(approvedUser);
    }

    private AdminUserData toData(AccountUser user) {
        return new AdminUserData(user.getId(), user.getName(), user.getUsername());
    }
}
