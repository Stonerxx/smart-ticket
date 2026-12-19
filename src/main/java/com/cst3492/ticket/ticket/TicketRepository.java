package com.cst3492.ticket.ticket;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class TicketRepository {

    @PersistenceContext(unitName = "smartticketPU")
    private EntityManager entityManager;

    public void persist(Ticket ticket) {
        entityManager.persist(ticket);
    }

    public void persist(ApprovalRecord approvalRecord) {
        entityManager.persist(approvalRecord);
    }

    public Optional<Ticket> findById(long id) {
        return Optional.ofNullable(entityManager.find(Ticket.class, id));
    }

    public Optional<Ticket> findByIdForUpdate(long id) {
        return Optional.ofNullable(entityManager.find(Ticket.class, id, LockModeType.PESSIMISTIC_WRITE));
    }

    public List<Ticket> findAll(TicketStatus status) {
        String jpql = "SELECT t FROM Ticket t JOIN FETCH t.submittedBy"
                + (status == null ? "" : " WHERE t.status = :status")
                + " ORDER BY t.createdAt DESC, t.id DESC";
        TypedQuery<Ticket> query = entityManager.createQuery(jpql, Ticket.class);
        if (status != null) {
            query.setParameter("status", status);
        }
        return query.getResultList();
    }

    public List<Ticket> findBySubmitter(long submitterId, TicketStatus status) {
        String jpql = "SELECT t FROM Ticket t JOIN FETCH t.submittedBy"
                + " WHERE t.submittedBy.id = :submitterId"
                + (status == null ? "" : " AND t.status = :status")
                + " ORDER BY t.createdAt DESC, t.id DESC";
        TypedQuery<Ticket> query = entityManager.createQuery(jpql, Ticket.class)
                .setParameter("submitterId", submitterId);
        if (status != null) {
            query.setParameter("status", status);
        }
        return query.getResultList();
    }

    public Optional<ApprovalRecord> findApprovalByTicketId(long ticketId) {
        List<ApprovalRecord> matches = entityManager
                .createQuery("SELECT a FROM ApprovalRecord a JOIN FETCH a.reviewer"
                        + " WHERE a.ticket.id = :ticketId", ApprovalRecord.class)
                .setParameter("ticketId", ticketId)
                .setMaxResults(1)
                .getResultList();
        return matches.stream().findFirst();
    }

    public void flush() {
        entityManager.flush();
    }
}
