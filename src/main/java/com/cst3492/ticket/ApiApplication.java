package com.cst3492.ticket;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * JAX-RS entry point. Every REST resource is served under {@code /api}.
 */
@ApplicationPath("/api")
public class ApiApplication extends Application {
}
