package com.cst3492.ticket.audit;

import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.ticket.AiMode;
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
public class AuditService {
    @PersistenceContext(unitName = "smartticketPU")
    private EntityManager em;

    @Transactional(REQUIRES_NEW)
    public void submitted(@ObservesAsync TicketSubmittedEvent event) {
        Ticket ticket = em.getReference(Ticket.class, event.ticketId());
        User actor = em.getReference(User.class, event.actorId());
        em.persist(new AuditLog(ticket, actor, AuditAction.TICKET_SUBMITTED, "员工提交工单", event.occurredAt()));
        boolean fallback = event.aiMode() == AiMode.FALLBACK;
        em.persist(new AuditLog(ticket, actor, fallback ? AuditAction.AI_FALLBACK : AuditAction.AI_ASSESSED,
                fallback ? "AI 评估已降级，需人工复核" : "已完成辅助评估（" + event.aiMode() + "）",
                event.occurredAt()));
    }

    @Transactional(REQUIRES_NEW)
    public void decided(@ObservesAsync TicketDecidedEvent event) {
        boolean approved = event.decision() == Decision.APPROVE;
        em.persist(new AuditLog(em.getReference(Ticket.class, event.ticketId()),
                em.getReference(User.class, event.actorId()),
                approved ? AuditAction.APPROVED : AuditAction.REJECTED,
                approved ? "管理员已通过申请" : "管理员已驳回申请", event.decidedAt()));
    }

    @Transactional
    public List<AuditLog.Entry> timeline(SessionUser actor, long ticketId) {
        Ticket ticket = em.find(Ticket.class, ticketId);
        if (ticket == null || (actor.role() != Role.ADMIN && ticket.getSubmittedBy().getId() != actor.id())) {
            throw new ApiException(Response.Status.NOT_FOUND, "TICKET_NOT_FOUND", "Ticket not found.");
        }
        return em.createQuery("SELECT a FROM AuditLog a JOIN FETCH a.actor WHERE a.ticket.id = :id "
                        + "ORDER BY a.createdAt ASC, a.id ASC", AuditLog.class)
                .setParameter("id", ticketId).getResultList().stream().map(AuditLog::toEntry).toList();
    }
}
