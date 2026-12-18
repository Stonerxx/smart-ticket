package com.cst3492.ticket.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

/**
 * Creates the small set of demo accounts used by the UI and API demonstrations.
 * These credentials are for the course demo only and must not be reused.
 */
@ApplicationScoped
public class SeedService {

    @Inject
    private UserRepository users;

    @Inject
    private PasswordHasher passwordHasher;

    @Transactional
    public void ensureDemoUsers() {
        createIfMissing("employee", "Demo Employee", "employee123", Role.EMPLOYEE);
        createIfMissing("employee2", "Demo Employee 2", "employee123", Role.EMPLOYEE);
        createIfMissing("admin", "Demo Admin", "admin123", Role.ADMIN);
    }

    private void createIfMissing(String username, String displayName, String password, Role role) {
        if (users.findByUsername(username).isPresent()) {
            return;
        }
        users.persist(new User(username, displayName, passwordHasher.hash(password), role));
    }
}
