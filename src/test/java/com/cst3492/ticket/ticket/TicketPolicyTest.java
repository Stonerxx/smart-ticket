package com.cst3492.ticket.ticket;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.common.ApiException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketPolicyTest {

    @Test
    void approvesAndRejectsOnlyPendingTickets() {
        assertEquals(TicketStatus.APPROVED,
                TicketPolicy.nextStatus(TicketStatus.PENDING_APPROVAL, Decision.APPROVE));
        assertEquals(TicketStatus.REJECTED,
                TicketPolicy.nextStatus(TicketStatus.PENDING_APPROVAL, Decision.REJECT));
    }

    @Test
    void rejectsIllegalStateTransitions() {
        for (TicketStatus status : new TicketStatus[]{
                TicketStatus.SUBMITTED, TicketStatus.APPROVED, TicketStatus.REJECTED}) {
            ApiException exception = assertThrows(ApiException.class,
                    () -> TicketPolicy.nextStatus(status, Decision.APPROVE));
            assertEquals(Response.Status.CONFLICT, exception.getStatus());
            assertEquals("INVALID_TICKET_STATE", exception.getCode());
        }
    }

    @Test
    void validatesRoleAndDecision() {
        ApiException employeeDecision = assertThrows(ApiException.class,
                () -> TicketPolicy.requireAdmin(Role.EMPLOYEE));
        assertEquals(Response.Status.FORBIDDEN, employeeDecision.getStatus());

        ApiException adminSubmission = assertThrows(ApiException.class,
                () -> TicketPolicy.requireEmployee(Role.ADMIN));
        assertEquals(Response.Status.FORBIDDEN, adminSubmission.getStatus());

        ApiException missingDecision = assertThrows(ApiException.class,
                () -> TicketPolicy.nextStatus(TicketStatus.PENDING_APPROVAL, null));
        assertEquals(Response.Status.BAD_REQUEST, missingDecision.getStatus());
        assertTrue(missingDecision.getFieldErrors().containsKey("decision"));
    }
}
