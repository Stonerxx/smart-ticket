package com.cst3492.ticket.ai;

import com.cst3492.ticket.ticket.AiMode;
import com.cst3492.ticket.ticket.Category;
import com.cst3492.ticket.ticket.Priority;
import com.cst3492.ticket.ticket.RiskLevel;

/**
 * Result of the AI assessment step. Fields may be null when no assessment is
 * available; the ticket still proceeds to human review.
 */
public record AiAssessment(
        Category category,
        Priority priority,
        RiskLevel riskLevel,
        String summary,
        String suggestion,
        AiMode aiMode,
        String aiModel
) {
}
