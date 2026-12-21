package com.cst3492.ticket.notification;

import com.cst3492.ticket.auth.AuthenticationSupport;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;

@Path("/notifications")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class NotificationResource {
    @Inject
    private NotificationService service;

    @GET
    public List<Notification.View> list(@Context HttpServletRequest request) {
        return service.list(AuthenticationSupport.requireUser(request));
    }

    @POST
    @Path("/{id}/read")
    public Response markRead(@PathParam("id") long id, @Context HttpServletRequest request) {
        service.markRead(AuthenticationSupport.requireUser(request), id);
        return Response.noContent().build();
    }
}
