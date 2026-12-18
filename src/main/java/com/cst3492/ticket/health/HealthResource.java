package com.cst3492.ticket.health;

import com.cst3492.ticket.auth.PublicEndpoint;
import jakarta.enterprise.context.RequestScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.Map;

/**
 * Minimal readiness endpoint used to verify packaging and deployment.
 */
@Path("/health")
@RequestScoped
public class HealthResource {

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @PublicEndpoint
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "service", "smart-ticket"
        );
    }
}
