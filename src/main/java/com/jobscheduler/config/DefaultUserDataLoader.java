package com.jobscheduler.config;

import com.jobscheduler.model.UserAccount;
import com.jobscheduler.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DefaultUserDataLoader implements CommandLineRunner {

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Value("${security.user.username:user}")
    private String userName;

    @Value("${security.user.password:change-me-user}")
    private String userPassword;

    @Value("${security.admin.username:admin}")
    private String adminName;

    @Value("${security.admin.password:change-me-admin}")
    private String adminPassword;

    public DefaultUserDataLoader(UserAccountRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        createDefaultAccount(userName, userPassword, "USER");
        createDefaultAccount(adminName, adminPassword, "ADMIN");
    }

    private void createDefaultAccount(String username, String rawPassword, String role) {
        if (repository.existsByUsername(username)) {
            return;
        }

        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setPassword(passwordEncoder.encode(rawPassword));
        account.setRole(role);
        account.setEnabled(true);
        repository.save(account);
    }
}
