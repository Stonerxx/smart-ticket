package com.cst3492.ticket.ticket;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TicketDecisionRequest {

    @NotNull
    private Decision decision;

    @Size(max = 1000)
    private String comment;

    public TicketDecisionRequest() {
    }

    public TicketDecisionRequest(Decision decision, String comment) {
        this.decision = decision;
        this.comment = comment;
    }

    public Decision getDecision() {
        return decision;
    }

    public void setDecision(Decision decision) {
        this.decision = decision;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
