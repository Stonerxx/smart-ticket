package com.cst3492.ticket.audit;

import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.auth.UserView;
import com.cst3492.ticket.ticket.Ticket;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "audit_logs", indexes = @Index(columnList = "ticket_id, created_at"))
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AuditAction action;

    @Column(nullable = false)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuditLog() {
    }

    AuditLog(Ticket ticket, User actor, AuditAction action, String detail, Instant createdAt) {
        this.ticket = ticket;
        this.actor = actor;
        this.action = action;
        this.detail = detail;
        this.createdAt = createdAt;
    }

    public static class Entry {
        public long id;
        public long ticketId;
        public UserView actor;
        public AuditAction action;
        public String detail;
        public String createdAt;
    }

    Entry toEntry() {
        Entry entry = new Entry();
        entry.id = id;
        entry.ticketId = ticket.getId();
        entry.actor = UserView.from(actor);
        entry.action = action;
        entry.detail = detail;
        entry.createdAt = createdAt.toString();
        return entry;
    }
}
