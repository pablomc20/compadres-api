package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BaseCustomException {

    public ResourceNotFoundException(String description) {
        super("RESOURCE_NOT_FOUND", description, HttpStatus.NOT_FOUND);
    }
}
