package com.cst3492.ticket.audit;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.ticket.Ticket;
import jakarta.persistence.EntityManager;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {
    @Mock EntityManager em;
    @InjectMocks AuditService service;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void missingAndForeignTicketsAreIndistinguishable(boolean exists) {
        if (exists) {
            var ticket = mock(Ticket.class);
            var owner = mock(User.class);
            when(em.find(Ticket.class, 42L)).thenReturn(ticket);
            when(ticket.getSubmittedBy()).thenReturn(owner);
            when(owner.getId()).thenReturn(2L);
        }
        var actor = new SessionUser(1L, "employee", "Demo", Role.EMPLOYEE);
        var error = assertThrows(ApiException.class, () -> service.timeline(actor, 42L));
        assertEquals(Response.Status.NOT_FOUND, error.getStatus());
        assertEquals("TICKET_NOT_FOUND", error.getCode());
        verify(em).find(Ticket.class, 42L);
        verifyNoMoreInteractions(em);
    }
}
