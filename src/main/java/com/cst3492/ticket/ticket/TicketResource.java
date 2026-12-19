package com.cst3492.ticket.ticket;

import com.cst3492.ticket.auth.AuthenticationSupport;
import com.cst3492.ticket.auth.SessionUser;
import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.common.ValidationService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Path("/tickets")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class TicketResource {

    @Inject
    private TicketService ticketService;

    @Inject
    private ValidationService validationService;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(TicketCreateRequest requestBody, @Context HttpServletRequest request) {
        SessionUser actor = AuthenticationSupport.requireUser(request);
        validationService.validate(requestBody);
        TicketDetail detail = ticketService.create(actor, requestBody);
        return Response.created(URI.create("/api/tickets/" + detail.getId()))
                .entity(detail)
                .build();
    }

    @GET
    public List<TicketSummary> list(@QueryParam("status") String statusParameter,
                                    @Context HttpServletRequest request) {
        SessionUser actor = AuthenticationSupport.requireUser(request);
        TicketStatus status = parseStatus(statusParameter);
        return ticketService.list(actor, status);
    }

    @GET
    @Path("/{id}")
    public TicketDetail get(@PathParam("id") long ticketId, @Context HttpServletRequest request) {
        SessionUser actor = AuthenticationSupport.requireUser(request);
        return ticketService.get(actor, ticketId);
    }

    @POST
    @Path("/{id}/decision")
    @Consumes(MediaType.APPLICATION_JSON)
    public TicketDetail decide(@PathParam("id") long ticketId,
                               TicketDecisionRequest requestBody,
                               @Context HttpServletRequest request) {
        SessionUser actor = AuthenticationSupport.requireUser(request);
        validationService.validate(requestBody);
        return ticketService.decide(actor, ticketId, requestBody);
    }

    private TicketStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return TicketStatus.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(Response.Status.BAD_REQUEST,
                    "VALIDATION_FAILED", "Query parameter validation failed.",
                    Map.of("status", "must be one of SUBMITTED, PENDING_APPROVAL, APPROVED, REJECTED"));
        }
    }
}
