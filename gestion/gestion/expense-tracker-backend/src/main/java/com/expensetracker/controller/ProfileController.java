package com.expensetracker.controller;

import com.expensetracker.model.ProfileData;
import com.expensetracker.services.ProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ProfileData get() {
        return service.get();
    }

    @PutMapping
    public ProfileData save(@Valid @RequestBody ProfileData data) {
        return service.save(data);
    }
}
