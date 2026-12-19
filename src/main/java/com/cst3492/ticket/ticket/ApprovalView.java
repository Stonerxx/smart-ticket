package com.cst3492.ticket.ticket;

import com.cst3492.ticket.auth.UserView;

public class ApprovalView {

    private Decision decision;
    private String comment;
    private UserView reviewer;
    private String createdAt;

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

    public UserView getReviewer() {
        return reviewer;
    }

    public void setReviewer(UserView reviewer) {
        this.reviewer = reviewer;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
