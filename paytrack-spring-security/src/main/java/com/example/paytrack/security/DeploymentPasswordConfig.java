package com.example.paytrack.security;

import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@ConditionalOnProperty(
        name = "paytrack.deployment.secure-passwords",
        havingValue = "true"
)
public class DeploymentPasswordConfig {

    @Bean
    @DependsOnDatabaseInitialization
    public InitializingBean secureSeededPasswords(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transactionTemplate,
            @Value("${paytrack.admin.a.password}") String adminAPassword,
            @Value("${paytrack.admin.b.password}") String adminBPassword) {

        return () -> {

            validatePassword(adminAPassword);
            validatePassword(adminBPassword);

            if (adminAPassword.equals(adminBPassword)) {
                throw new IllegalStateException(
                        "Admin passwords must be different"
                );
            }

            transactionTemplate.executeWithoutResult(status -> {

                updatePassword(
                        jdbcTemplate,
                        passwordEncoder,
                        "adminA@paytrack.com",
                        adminAPassword
                );

                updatePassword(
                        jdbcTemplate,
                        passwordEncoder,
                        "adminB@paytrack.com",
                        adminBPassword
                );
            });
        };
    }

    private void validatePassword(String password) {

        if (password == null
                || password.length() < 16
                || password.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8
                ).length > 72) {

            throw new IllegalStateException(
                    "Invalid deployment admin password length"
            );
        }
    }

    private void updatePassword(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            String email,
            String password) {

        int updated = jdbcTemplate.update(
                "UPDATE app_users SET password = ? WHERE email = ?",
                passwordEncoder.encode(password),
                email
        );

        if (updated != 1) {
            throw new IllegalStateException(
                    "Unable to secure seeded admin account"
            );
        }
    }
}