package com.cst3492.ticket.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error body returned by the REST API.
 */
public class ApiError {

    private String code;
    private String message;
    private Map<String, String> fieldErrors = new LinkedHashMap<>();

    public ApiError() {
    }

    public ApiError(String code, String message) {
        this(code, message, Map.of());
    }

    public ApiError(String code, String message, Map<String, String> fieldErrors) {
        this.code = code;
        this.message = message;
        this.fieldErrors = fieldErrors == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(fieldErrors);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public void setFieldErrors(Map<String, String> fieldErrors) {
        this.fieldErrors = fieldErrors == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(fieldErrors);
    }
}
