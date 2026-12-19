package com.cst3492.ticket.ticket;

import com.cst3492.ticket.auth.UserView;

import java.time.Instant;

public final class TicketMapper {

    private TicketMapper() {
    }

    public static TicketSummary toSummary(Ticket ticket) {
        TicketSummary view = new TicketSummary();
        fillSummary(view, ticket);
        return view;
    }

    public static TicketDetail toDetail(Ticket ticket, ApprovalRecord approvalRecord) {
        TicketDetail view = new TicketDetail();
        fillSummary(view, ticket);
        view.setDescription(ticket.getDescription());
        view.setSummary(ticket.getSummary());
        view.setSuggestion(ticket.getSuggestion());
        if (approvalRecord != null) {
            view.setApproval(toApprovalView(approvalRecord));
        }
        return view;
    }

    public static ApprovalView toApprovalView(ApprovalRecord approvalRecord) {
        ApprovalView view = new ApprovalView();
        view.setDecision(approvalRecord.getDecision());
        view.setComment(approvalRecord.getComment());
        view.setReviewer(UserView.from(approvalRecord.getReviewer()));
        view.setCreatedAt(timestamp(approvalRecord.getCreatedAt()));
        return view;
    }

    private static void fillSummary(TicketSummary view, Ticket ticket) {
        view.setId(ticket.getId());
        view.setTitle(ticket.getTitle());
        view.setStatus(ticket.getStatus());
        view.setCategory(ticket.getCategory());
        view.setPriority(ticket.getPriority());
        view.setRiskLevel(ticket.getRiskLevel());
        view.setAiMode(ticket.getAiMode());
        view.setAiModel(ticket.getAiModel());
        view.setSubmittedBy(UserView.from(ticket.getSubmittedBy()));
        view.setCreatedAt(timestamp(ticket.getCreatedAt()));
        view.setUpdatedAt(timestamp(ticket.getUpdatedAt()));
    }

    private static String timestamp(Instant instant) {
        return instant == null ? null : instant.toString();
    }
}
