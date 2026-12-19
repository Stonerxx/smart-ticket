package com.cst3492.ticket.auth;

import com.cst3492.ticket.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;

/**
 * Shared helpers for reading the authenticated user from the HTTP session.
 * Other feature modules can use this to avoid trusting client-supplied user ids.
 */
public final class AuthenticationSupport {

    public static final String SESSION_USER_ATTRIBUTE = "com.cst3492.ticket.auth.sessionUser";

    private AuthenticationSupport() {
    }

    public static SessionUser requireUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object attribute = session == null ? null : session.getAttribute(SESSION_USER_ATTRIBUTE);
        if (attribute instanceof SessionUser sessionUser) {
            return sessionUser;
        }
        throw new ApiException(Response.Status.UNAUTHORIZED,
                "UNAUTHENTICATED", "Authentication is required.");
    }
}
