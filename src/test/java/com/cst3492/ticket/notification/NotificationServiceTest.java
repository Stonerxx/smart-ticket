package com.cst3492.ticket.notification;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.ticket.AiMode;
import com.cst3492.ticket.ticket.Ticket;
import com.cst3492.ticket.ticket.event.TicketSubmittedEvent;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    @Mock EntityManager em;
    @Mock TypedQuery<User> admins;
    @InjectMocks NotificationService service;

    @Test
    void notifiesEachAdministratorWithoutCopyingTicketText() {
        when(em.createQuery(anyString(), eq(User.class))).thenReturn(admins);
        when(admins.setParameter("role", Role.ADMIN)).thenReturn(admins);
        User first = mock(User.class);
        User second = mock(User.class);
        when(admins.getResultList()).thenReturn(List.of(first, second));
        when(em.getReference(Ticket.class, 5L)).thenReturn(mock(Ticket.class));
        service.submitted(new TicketSubmittedEvent(5, 1, "secret-title", AiMode.MOCK, null, Instant.EPOCH));
        var rows = ArgumentCaptor.forClass(Notification.class);
        verify(em, times(2)).persist(rows.capture());
        var recipients = rows.getAllValues().stream().map(Notification::recipient).toList();
        assertEquals(List.of(first, second), recipients);
        assertTrue(rows.getAllValues().stream().noneMatch(n -> n.message().contains("secret-title")));
    }
}
