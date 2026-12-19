package com.cst3492.ticket.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.Optional;

@ApplicationScoped
public class AuthService {

    @Inject
    private UserRepository users;

    @Inject
    private PasswordHasher passwordHasher;

    @Transactional
    public Optional<SessionUser> authenticate(String username, String password) {
        if (username == null || password == null) {
            return Optional.empty();
        }

        String normalizedUsername = username.trim();
        if (normalizedUsername.isEmpty()) {
            return Optional.empty();
        }

        return users.findByUsername(normalizedUsername)
                .filter(user -> passwordHasher.verify(password, user.getPasswordHash()))
                .map(SessionUser::from);
    }
}
