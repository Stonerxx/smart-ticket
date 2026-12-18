package com.cst3492.ticket.common;

import jakarta.json.bind.JsonbException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * RESTEasy wraps JSON-B parser failures in a ProcessingException. Map that
 * specific client-input case to 400 while keeping other processing failures
 * as server errors.
 */
@Provider
public class ProcessingExceptionMapper implements ExceptionMapper<ProcessingException> {

    private static final Logger LOGGER = Logger.getLogger(ProcessingExceptionMapper.class.getName());

    @Override
    public Response toResponse(ProcessingException exception) {
        Throwable cause = exception.getCause();
        while (cause != null) {
            if (cause instanceof JsonbException) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .type(MediaType.APPLICATION_JSON_TYPE)
                        .entity(new ApiError("BAD_REQUEST", "Malformed JSON request body."))
                        .build();
            }
            cause = cause.getCause();
        }

        LOGGER.log(Level.SEVERE, "Unhandled request processing error", exception);
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(new ApiError("INTERNAL_ERROR", "An unexpected error occurred."))
                .build();
    }
}
