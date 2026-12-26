package com.admitflow.Security.Auth.Seeds;

import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Repo.UserRepo;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SuperAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminInitializer.class);

    private final UserRepo usersRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.super-admin.email:}")
    private String email;

    @Value("${app.super-admin.password:}")
    private String rawPassword;

    public SuperAdminInitializer(UserRepo usersRepo, PasswordEncoder passwordEncoder) {
        this.usersRepo = usersRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usersRepo.existsByRole(Role.SUPER_ADMIN)) {
            return;
        }

        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String password = rawPassword == null ? "" : rawPassword;

        if (normalizedEmail.isBlank() || password.isBlank()) {
            log.warn("No SUPER_ADMIN found and app.super-admin credentials are incomplete; skipping bootstrap.");
            return;
        }

        Users admin = new Users(
                null,
                normalizedEmail,
                passwordEncoder.encode(password),
                Role.SUPER_ADMIN
        );

        usersRepo.save(admin);
        log.info("Bootstrapped default SUPER_ADMIN userId={} email={} password={}",
                admin.getUserId(),email,password);
    }
}