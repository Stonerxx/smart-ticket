package com.cst3492.ticket.auth;

import jakarta.annotation.Priority;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import java.lang.reflect.Method;

/**
 * Requires a session for every REST endpoint except explicitly public ones.
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthenticationFilter implements ContainerRequestFilter {

    private static final String UNAUTHENTICATED_BODY =
            "{\"code\":\"UNAUTHENTICATED\",\"message\":\"Authentication is required.\",\"fieldErrors\":{}}";

    @Context
    private ResourceInfo resourceInfo;

    @Context
    private HttpServletRequest request;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if (isPublicEndpoint()) {
            return;
        }

        HttpSession session = request.getSession(false);
        Object attribute = session == null
                ? null
                : session.getAttribute(AuthenticationSupport.SESSION_USER_ATTRIBUTE);
        if (attribute instanceof SessionUser) {
            return;
        }

        requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(UNAUTHENTICATED_BODY)
                .build());
    }

    private boolean isPublicEndpoint() {
        Method method = resourceInfo.getResourceMethod();
        if (method != null && method.isAnnotationPresent(PublicEndpoint.class)) {
            return true;
        }
        Class<?> resourceClass = resourceInfo.getResourceClass();
        return resourceClass != null && resourceClass.isAnnotationPresent(PublicEndpoint.class);
    }
}
