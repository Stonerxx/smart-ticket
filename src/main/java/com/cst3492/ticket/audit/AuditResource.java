package com.cst3492.ticket.audit;

import com.cst3492.ticket.auth.AuthenticationSupport;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/tickets/{id}/audit")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class AuditResource {
    @Inject
    private AuditService service;

    @GET
    public List<AuditLog.Entry> timeline(@PathParam("id") long id, @Context HttpServletRequest request) {
        return service.timeline(AuthenticationSupport.requireUser(request), id);
    }
}
