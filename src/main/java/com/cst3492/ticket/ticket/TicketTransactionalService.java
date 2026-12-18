package com.cst3492.ticket.ticket;

import com.cst3492.ticket.ai.AiAssessment;
import com.cst3492.ticket.auth.Role;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.auth.User;
import com.cst3492.ticket.auth.UserRepository;
import com.cst3492.ticket.common.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.List;

/**
 * Transactional boundary for ticket reads and writes. The non-transactional
 * facade in {@link TicketService} calls this bean so external AI calls and
 * post-commit event publishing do not hold a database transaction.
 */
@ApplicationScoped
public class TicketTransactionalService {

    @Inject
    private TicketRepository tickets;

    @Inject
    private UserRepository users;

    @Transactional
    public TicketDetail create(SessionUser actor, TicketCreateRequest request, AiAssessment assessment) {
        TicketPolicy.requireEmployee(actor.role());
        User submitter = users.findById(actor.id())
                .orElseThrow(TicketTransactionalService::unauthenticated);

        Ticket ticket = new Ticket(request.getTitle(), request.getDescription(), submitter);
        ticket.setStatus(TicketStatus.PENDING_APPROVAL);
        if (assessment == null) {
            ticket.setAiMode(AiMode.FALLBACK);
        } else {
            ticket.setAiMode(assessment.aiMode() == null ? AiMode.FALLBACK : assessment.aiMode());
            ticket.setCategory(assessment.category());
            ticket.setPriority(assessment.priority());
            ticket.setRiskLevel(assessment.riskLevel());
            ticket.setSummary(assessment.summary());
            ticket.setSuggestion(assessment.suggestion());
            ticket.setAiModel(assessment.aiModel());
        }

        tickets.persist(ticket);
        tickets.flush();
        return TicketMapper.toDetail(ticket, null);
    }

    @Transactional
    public List<TicketSummary> list(SessionUser actor, TicketStatus status) {
        List<Ticket> matches = actor.role() == Role.ADMIN
                ? tickets.findAll(status)
                : tickets.findBySubmitter(actor.id(), status);
        return matches.stream().map(TicketMapper::toSummary).toList();
    }

    @Transactional
    public TicketDetail get(SessionUser actor, long ticketId) {
        Ticket ticket = tickets.findById(ticketId).orElseThrow(TicketTransactionalService::notFound);
        if (actor.role() != Role.ADMIN && ticket.getSubmittedBy().getId() != actor.id()) {
            throw notFound();
        }
        ApprovalRecord approval = tickets.findApprovalByTicketId(ticketId).orElse(null);
        return TicketMapper.toDetail(ticket, approval);
    }

    @Transactional
    public TicketDetail decide(SessionUser actor, long ticketId, TicketDecisionRequest request) {
        TicketPolicy.requireAdmin(actor.role());
        Ticket ticket = tickets.findByIdForUpdate(ticketId)
                .orElseThrow(TicketTransactionalService::notFound);
        TicketStatus nextStatus = TicketPolicy.nextStatus(ticket.getStatus(), request.getDecision());
        User reviewer = users.findById(actor.id())
                .orElseThrow(TicketTransactionalService::unauthenticated);

        ticket.setStatus(nextStatus);
        String comment = request.getComment();
        if (comment != null && comment.isBlank()) {
            comment = null;
        }
        ApprovalRecord approval = new ApprovalRecord(ticket, reviewer, request.getDecision(), comment);
        tickets.persist(approval);
        tickets.flush();
        return TicketMapper.toDetail(ticket, approval);
    }

    private static ApiException notFound() {
        return new ApiException(Response.Status.NOT_FOUND, "TICKET_NOT_FOUND", "Ticket not found.");
    }

    private static ApiException unauthenticated() {
        return new ApiException(Response.Status.UNAUTHORIZED,
                "UNAUTHENTICATED", "Authenticated user no longer exists.");
    }
}
