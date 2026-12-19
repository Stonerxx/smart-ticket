package com.cst3492.ticket.ticket;

import com.cst3492.ticket.ai.AiAssessment;
import com.cst3492.ticket.ai.AiAssessmentService;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.ticket.event.TicketDecidedEvent;
import com.cst3492.ticket.ticket.event.TicketSubmittedEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Orchestrates the ticket use cases. AI assessment runs outside the database
 * transaction, and async domain events are published only after the
 * transactional method has committed successfully.
 */
@ApplicationScoped
public class TicketService {

    private static final Logger LOGGER = Logger.getLogger(TicketService.class.getName());
    private static final int MAX_SUMMARY_LENGTH = 200;
    private static final int MAX_SUGGESTION_LENGTH = 500;
    private static final int MAX_AI_MODEL_LENGTH = 128;

    @Inject
    private TicketTransactionalService transactionalService;

    @Inject
    private Instance<AiAssessmentService> aiServices;

    @Inject
    private Event<TicketSubmittedEvent> submittedEvents;

    @Inject
    private Event<TicketDecidedEvent> decidedEvents;

    public TicketDetail create(SessionUser actor, TicketCreateRequest request) {
        TicketPolicy.requireEmployee(actor.role());
        AiAssessment assessment = resolveAssessment(request);
        TicketDetail detail = transactionalService.create(actor, request, assessment);
        publishSubmitted(actor, detail);
        return detail;
    }

    public List<TicketSummary> list(SessionUser actor, TicketStatus status) {
        return transactionalService.list(actor, status);
    }

    public TicketDetail get(SessionUser actor, long ticketId) {
        return transactionalService.get(actor, ticketId);
    }

    public TicketDetail decide(SessionUser actor, long ticketId, TicketDecisionRequest request) {
        TicketDetail detail = transactionalService.decide(actor, ticketId, request);
        publishDecided(actor, detail);
        return detail;
    }

    private AiAssessment resolveAssessment(TicketCreateRequest request) {
        if (aiServices.isUnsatisfied()) {
            LOGGER.warning("AI assessment service is not installed; using fallback assessment.");
            return fallbackAssessment();
        }

        try {
            AiAssessment assessment = aiServices.get().assess(request.getTitle(), request.getDescription());
            if (assessment == null || assessment.aiMode() == null) {
                LOGGER.warning("AI assessment returned no usable result; using fallback assessment.");
                return fallbackAssessment();
            }
            if (!isCompleteAssessment(assessment)) {
                LOGGER.warning("AI assessment is incomplete; using fallback assessment.");
                return fallbackAssessment();
            }
            if (tooLong(assessment.summary(), MAX_SUMMARY_LENGTH)
                    || tooLong(assessment.suggestion(), MAX_SUGGESTION_LENGTH)
                    || tooLong(assessment.aiModel(), MAX_AI_MODEL_LENGTH)) {
                LOGGER.warning("AI assessment exceeded field limits; using fallback assessment.");
                return fallbackAssessment();
            }
            return assessment;
        } catch (RuntimeException exception) {
            // Do not log raw provider messages or stack traces: they may contain
            // request content, URLs, or credentials from a remote provider.
            LOGGER.warning("AI assessment failed; using fallback assessment.");
            LOGGER.log(Level.FINE, "AI assessment failure type: {0}",
                    exception.getClass().getSimpleName());
            return fallbackAssessment();
        }
    }

    private static boolean isCompleteAssessment(AiAssessment assessment) {
        if (assessment.aiMode() != AiMode.LLM && assessment.aiMode() != AiMode.MOCK) {
            return true;
        }
        return assessment.category() != null
                && assessment.priority() != null
                && assessment.riskLevel() != null
                && assessment.summary() != null
                && !assessment.summary().isBlank()
                && assessment.suggestion() != null
                && !assessment.suggestion().isBlank();
    }

    private static boolean tooLong(String value, int maxLength) {
        return value != null && value.length() > maxLength;
    }

    private static AiAssessment fallbackAssessment() {
        return new AiAssessment(null, null, null, null, null, AiMode.FALLBACK, null);
    }

    private void publishSubmitted(SessionUser actor, TicketDetail detail) {
        TicketSubmittedEvent event = new TicketSubmittedEvent(
                detail.getId(),
                actor.id(),
                detail.getTitle(),
                detail.getAiMode(),
                detail.getAiModel(),
                Instant.now());
        try {
            submittedEvents.fireAsync(event).whenComplete((ignored, error) -> {
                if (error != null) {
                    LOGGER.log(Level.WARNING,
                            "TicketSubmittedEvent observer failed for ticket " + detail.getId(), error);
                }
            });
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING,
                    "Could not publish TicketSubmittedEvent for ticket " + detail.getId(), exception);
        }
    }

    private void publishDecided(SessionUser actor, TicketDetail detail) {
        ApprovalView approval = detail.getApproval();
        if (approval == null) {
            LOGGER.warning("Ticket decision succeeded but approval data is missing; skipping event for ticket "
                    + detail.getId());
            return;
        }

        TicketDecidedEvent event = new TicketDecidedEvent(
                detail.getId(),
                actor.id(),
                detail.getSubmittedBy().getId(),
                detail.getTitle(),
                approval.getDecision(),
                approval.getComment(),
                Instant.parse(approval.getCreatedAt()));
        try {
            decidedEvents.fireAsync(event).whenComplete((ignored, error) -> {
                if (error != null) {
                    LOGGER.log(Level.WARNING,
                            "TicketDecidedEvent observer failed for ticket " + detail.getId(), error);
                }
            });
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING,
                    "Could not publish TicketDecidedEvent for ticket " + detail.getId(), exception);
        }
    }
}
