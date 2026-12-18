package com.cst3492.ticket.auth;

import java.io.Serializable;

/**
 * Immutable user snapshot stored in the HTTP session.
 */
public record SessionUser(long id, String username, String displayName, Role role) implements Serializable {

    private static final long serialVersionUID = 1L;

    public static SessionUser from(User user) {
        return new SessionUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
    }
}
