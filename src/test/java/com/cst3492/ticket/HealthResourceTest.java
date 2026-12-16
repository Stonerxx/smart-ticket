package com.cst3492.ticket;

import com.cst3492.ticket.health.HealthResource;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HealthResourceTest {

    @Test
    void healthEndpointReportsUp() {
        Map<String, String> body = new HealthResource().health();

        assertEquals("UP", body.get("status"));
        assertEquals("smart-ticket", body.get("service"));
    }
}
