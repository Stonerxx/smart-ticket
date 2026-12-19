package com.cst3492.ticket.ticket;

public class TicketDetail extends TicketSummary {

    private String description;
    private String summary;
    private String suggestion;
    private ApprovalView approval;

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }

    public ApprovalView getApproval() {
        return approval;
    }

    public void setApproval(ApprovalView approval) {
        this.approval = approval;
    }
}
