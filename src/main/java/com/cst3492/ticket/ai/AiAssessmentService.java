package com.cst3492.ticket.ai;

/**
 * Contract between the ticket module and the AI module.
 *
 * The implementation belongs to the AI work package and should provide the
 * real LLM path, mock mode, and deterministic fallback. The ticket service
 * also treats a missing bean or a runtime failure as a fallback so that ticket
 * submission remains usable while the AI module is being integrated.
 */
public interface AiAssessmentService {

    AiAssessment assess(String title, String description);
}
