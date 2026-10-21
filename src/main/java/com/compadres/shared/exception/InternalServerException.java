package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

public class InternalServerException extends BaseCustomException {

    public InternalServerException(String error, String description) {
        super(error, description, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
