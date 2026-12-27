package com.jobscheduler.controller;

import com.jobscheduler.model.UserAccount;
import com.jobscheduler.model.dto.CreateUserRequest;
import com.jobscheduler.model.dto.UserResponse;
import com.jobscheduler.repository.UserAccountRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserAccountRepository repository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    public UserController(
        UserAccountRepository repository,
        org.springframework.security.crypto.password.PasswordEncoder passwordEncoder
    ) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public List<UserResponse> findAll() {
        return repository.findAll().stream()
            .map(this::toResponse)
            .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        if (repository.existsByUsername(request.getUsername())) {
            throw new IllegalStateException("Username already exists");
        }

        UserAccount account = new UserAccount();
        account.setUsername(request.getUsername());
        account.setPassword(passwordEncoder.encode(request.getPassword()));
        account.setRole(request.getRole());
        account.setEnabled(true);

        return toResponse(repository.save(account));
    }

    private UserResponse toResponse(UserAccount account) {
        return new UserResponse(account.getUsername(), account.getRole(), account.isEnabled());
    }
}
