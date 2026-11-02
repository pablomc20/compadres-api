package com.compadres.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class RateLimitExceededException extends BaseCustomException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String description) {
        this(description, 0);
    }

    public RateLimitExceededException(String description, long retryAfterSeconds) {
        super("RATE_LIMIT_EXCEEDED", description, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
