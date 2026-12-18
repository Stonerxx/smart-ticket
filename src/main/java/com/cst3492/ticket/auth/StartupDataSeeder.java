package com.cst3492.ticket.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.servlet.ServletContext;

import java.util.logging.Logger;

/**
 * Runs the demo-data seed after the application scope is initialized.
 */
@ApplicationScoped
public class StartupDataSeeder {

    private static final Logger LOGGER = Logger.getLogger(StartupDataSeeder.class.getName());

    @Inject
    private SeedService seedService;

    void onStart(@Observes @Initialized(ApplicationScoped.class) ServletContext context) {
        seedService.ensureDemoUsers();
        LOGGER.info("SmartTicket demo users are ready.");
    }
}
