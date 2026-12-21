package com.cst3492.ticket.notification;

import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.ticket.Ticket;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "notifications", indexes = @Index(columnList = "recipient_id, created_at"))
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(nullable = false)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Notification() {
    }

    Notification(User recipient, Ticket ticket, String message, Instant createdAt) {
        this.recipient = recipient;
        this.ticket = ticket;
        this.message = message;
        this.createdAt = createdAt;
    }

    User recipient() {
        return recipient;
    }

    String message() {
        return message;
    }

    void markRead() {
        read = true;
    }

    public static class View {
        public long id;
        public long ticketId;
        public String message;
        public boolean read;
        public String createdAt;
    }

    View toView() {
        View view = new View();
        view.id = id;
        view.ticketId = ticket.getId();
        view.message = message;
        view.read = read;
        view.createdAt = createdAt.toString();
        return view;
    }
}
