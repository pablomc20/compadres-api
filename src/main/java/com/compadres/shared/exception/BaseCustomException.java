package com.compadres.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public abstract class BaseCustomException extends RuntimeException {

    private final String error;
    private final String description;
    private final HttpStatus status;

    protected BaseCustomException(String error, String description, HttpStatus status) {
        super(description);
        this.error = error;
        this.description = description;
        this.status = status;
    }

    public int getStatusCode() {
        return status.value();
    }
}
