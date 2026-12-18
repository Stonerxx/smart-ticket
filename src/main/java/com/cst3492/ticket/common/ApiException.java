package com.cst3492.ticket.common;

import jakarta.ws.rs.core.Response;

import java.util.Map;

/**
 * Application-level exception with an HTTP status and a stable API error code.
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Response.Status status;
    private final String code;
    private final Map<String, String> fieldErrors;

    public ApiException(Response.Status status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiException(Response.Status status, String code, String message,
                        Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }

    public Response.Status getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
