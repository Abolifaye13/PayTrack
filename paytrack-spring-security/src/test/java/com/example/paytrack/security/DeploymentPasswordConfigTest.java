package com.example.paytrack.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DeploymentPasswordConfigTest {

    private final DeploymentPasswordConfig config =
            new DeploymentPasswordConfig();

    private final JdbcTemplate jdbcTemplate =
            mock(JdbcTemplate.class);

    private final PasswordEncoder encoder =
            new BCryptPasswordEncoder();

    private final TransactionTemplate transactionTemplate =
            mock(TransactionTemplate.class);

    private void configureTransaction() {
        doAnswer(invocation -> {
            Consumer<org.springframework.transaction.TransactionStatus>
                    action = invocation.getArgument(0);

            action.accept(new SimpleTransactionStatus());
            return null;
        }).when(transactionTemplate)
                .executeWithoutResult(any());
    }

    @Test
    void rejectsShortPassword() {

        InitializingBean initializer =
                config.secureSeededPasswords(
                        jdbcTemplate,
                        encoder,
                        transactionTemplate,
                        "short",
                        "TestOnlyPasswordB123!"
                );

        assertThrows(
                IllegalStateException.class,
                initializer::afterPropertiesSet
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void rejectsIdenticalPasswords() {

        InitializingBean initializer =
                config.secureSeededPasswords(
                        jdbcTemplate,
                        encoder,
                        transactionTemplate,
                        "TestOnlyPassword123!",
                        "TestOnlyPassword123!"
                );

        assertThrows(
                IllegalStateException.class,
                initializer::afterPropertiesSet
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void updatesBothPasswordsUsingBCrypt() throws Exception {

        configureTransaction();

        String passwordA = "TestOnlyPasswordA123!";
        String passwordB = "TestOnlyPasswordB123!";

        String sql =
                "UPDATE app_users SET password = ? WHERE email = ?";

        when(jdbcTemplate.update(
                eq(sql),
                anyString(),
                anyString()
        )).thenReturn(1);

        InitializingBean initializer =
                config.secureSeededPasswords(
                        jdbcTemplate,
                        encoder,
                        transactionTemplate,
                        passwordA,
                        passwordB
                );

        initializer.afterPropertiesSet();

        verify(jdbcTemplate).update(
                eq(sql),
                argThat((String hash) -> encoder.matches(passwordA, hash)),
                eq("adminA@paytrack.com")
        );

        verify(jdbcTemplate).update(
                eq(sql),
                argThat((String hash) -> encoder.matches(passwordB, hash)),
                eq("adminB@paytrack.com")
        );
    }

    @Test
    void rejectsMissingSeededAccount() {

        configureTransaction();

        when(jdbcTemplate.update(
                anyString(),
                anyString(),
                anyString()
        )).thenReturn(0);

        InitializingBean initializer =
                config.secureSeededPasswords(
                        jdbcTemplate,
                        encoder,
                        transactionTemplate,
                        "TestOnlyPasswordA123!",
                        "TestOnlyPasswordB123!"
                );

        assertThrows(
                IllegalStateException.class,
                initializer::afterPropertiesSet
        );
    }
}