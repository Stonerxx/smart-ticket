package com.cst3492.ticket.ticket.event;

import com.cst3492.ticket.ticket.Decision;

import java.time.Instant;

/**
 * Immutable snapshot published after a human decision transaction commits.
 */
public record TicketDecidedEvent(
        long ticketId,
        long actorId,
        long submitterId,
        String title,
        Decision decision,
        String comment,
        Instant occurredAt
) {
}
