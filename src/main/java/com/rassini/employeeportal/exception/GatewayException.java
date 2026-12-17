package com.rassini.employeeportal.exception;

import org.springframework.http.HttpStatus;

public class GatewayException extends RuntimeException {

    private final HttpStatus status;
    private final String title;
    private final Integer upstreamStatus;

    public GatewayException(HttpStatus status, String title, String message) {
        this(status, title, message, null, null);
    }

    public GatewayException(HttpStatus status, String title, String message, Throwable cause) {
        this(status, title, message, null, cause);
    }

    public GatewayException(
            HttpStatus status,
            String title,
            String message,
            Integer upstreamStatus,
            Throwable cause
    ) {
        super(message, cause);
        this.status = status;
        this.title = title;
        this.upstreamStatus = upstreamStatus;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public Integer getUpstreamStatus() {
        return upstreamStatus;
    }
}
