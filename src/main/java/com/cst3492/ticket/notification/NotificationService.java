package com.cst3492.ticket.notification;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.ticket.Decision;
import com.cst3492.ticket.ticket.Ticket;
import com.cst3492.ticket.ticket.event.TicketDecidedEvent;
import com.cst3492.ticket.ticket.event.TicketSubmittedEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.List;

import static jakarta.transaction.Transactional.TxType.REQUIRES_NEW;

@ApplicationScoped
public class NotificationService {
    @PersistenceContext(unitName = "smartticketPU")
    private EntityManager em;

    @Transactional(REQUIRES_NEW)
    public void submitted(@ObservesAsync TicketSubmittedEvent event) {
        Ticket ticket = em.getReference(Ticket.class, event.ticketId());
        List<User> admins = em.createQuery("SELECT u FROM User u WHERE u.role = :role", User.class)
                .setParameter("role", Role.ADMIN).getResultList();
        for (User admin : admins) {
            em.persist(new Notification(admin, ticket, "工单 #" + event.ticketId() + " 等待审批", event.occurredAt()));
        }
    }

    @Transactional(REQUIRES_NEW)
    public void decided(@ObservesAsync TicketDecidedEvent event) {
        String result = event.decision() == Decision.APPROVE ? "已通过" : "已驳回";
        em.persist(new Notification(em.getReference(User.class, event.submitterId()),
                em.getReference(Ticket.class, event.ticketId()),
                "你的工单 #" + event.ticketId() + " " + result, event.decidedAt()));
    }

    @Transactional
    public List<Notification.View> list(SessionUser actor) {
        return em.createQuery("SELECT n FROM Notification n WHERE n.recipient.id = :owner "
                        + "ORDER BY n.createdAt DESC, n.id DESC", Notification.class)
                .setParameter("owner", actor.id()).getResultList().stream().map(Notification::toView).toList();
    }

    @Transactional
    public void markRead(SessionUser actor, long id) {
        Notification notification = em.createQuery("SELECT n FROM Notification n "
                        + "WHERE n.id = :id AND n.recipient.id = :owner", Notification.class)
                .setParameter("id", id).setParameter("owner", actor.id()).getResultList().stream().findFirst()
                .orElseThrow(() -> new ApiException(Response.Status.NOT_FOUND,
                        "NOTIFICATION_NOT_FOUND", "Notification not found."));
        notification.markRead();
    }
}
