package com.example.productagent.exception;

import org.springframework.http.HttpStatus;

public class AgentException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public AgentException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public AgentException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static AgentException badRequest(String code, String message) {
        return new AgentException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static AgentException notFound(String code, String message) {
        return new AgentException(HttpStatus.NOT_FOUND, code, message);
    }

    public static AgentException badGateway(String code, String message) {
        return new AgentException(HttpStatus.BAD_GATEWAY, code, message);
    }

    public static AgentException serviceUnavailable(String code, String message) {
        return new AgentException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
