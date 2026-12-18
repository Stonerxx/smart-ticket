package com.cst3492.ticket.ticket.event;

import com.cst3492.ticket.ticket.AiMode;

import java.time.Instant;

/**
 * Immutable snapshot published after a ticket transaction commits.
 */
public record TicketSubmittedEvent(
        long ticketId,
        long actorId,
        String title,
        AiMode aiMode,
        String aiModel,
        Instant occurredAt
) {
}
