package com.cst3492.ticket.auth;

import com.cst3492.ticket.common.ApiException;
import com.cst3492.ticket.common.ValidationService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/auth")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    private AuthService authService;

    @Inject
    private ValidationService validationService;

    @POST
    @Path("/login")
    @PublicEndpoint
    @Consumes(MediaType.APPLICATION_JSON)
    public UserView login(LoginRequest loginRequest, @Context HttpServletRequest request) {
        validationService.validate(loginRequest);

        SessionUser user = authService.authenticate(loginRequest.getUsername(), loginRequest.getPassword())
                .orElseThrow(() -> new ApiException(Response.Status.UNAUTHORIZED,
                        "INVALID_CREDENTIALS", "Invalid username or password."));

        HttpSession session = request.getSession(false);
        if (session == null) {
            session = request.getSession(true);
        } else {
            request.changeSessionId();
        }
        session.setAttribute(AuthenticationSupport.SESSION_USER_ATTRIBUTE, user);
        return UserView.from(user);
    }

    @GET
    @Path("/me")
    public UserView me(@Context HttpServletRequest request) {
        return UserView.from(AuthenticationSupport.requireUser(request));
    }

    @POST
    @Path("/logout")
    public Response logout(@Context HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return Response.noContent().build();
    }
}
