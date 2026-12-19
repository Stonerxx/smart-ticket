package com.cst3492.ticket.ticket;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.common.ApiException;
import jakarta.ws.rs.core.Response;

import java.util.Map;

public final class TicketPolicy {

    private TicketPolicy() {
    }

    public static void requireEmployee(Role role) {
        if (role != Role.EMPLOYEE) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "FORBIDDEN", "Only EMPLOYEE accounts can submit tickets.");
        }
    }

    public static void requireAdmin(Role role) {
        if (role != Role.ADMIN) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "FORBIDDEN", "Only ADMIN accounts can decide tickets.");
        }
    }

    public static TicketStatus nextStatus(TicketStatus current, Decision decision) {
        if (decision == null) {
            throw new ApiException(Response.Status.BAD_REQUEST,
                    "VALIDATION_FAILED", "Request validation failed.",
                    Map.of("decision", "must not be null"));
        }
        if (current != TicketStatus.PENDING_APPROVAL) {
            throw new ApiException(Response.Status.CONFLICT,
                    "INVALID_TICKET_STATE", "Only PENDING_APPROVAL tickets can be decided.");
        }
        return decision == Decision.APPROVE ? TicketStatus.APPROVED : TicketStatus.REJECTED;
    }
}
