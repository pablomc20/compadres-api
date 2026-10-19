package com.compadres.shared.exception;

import org.springframework.http.HttpStatus;

public class DataValidationException extends BaseCustomException {

    public DataValidationException(String description) {
        super("DATA_VALIDATION_ERROR", description, HttpStatus.BAD_REQUEST);
    }

    public DataValidationException(String error, String description) {
        super(error, description, HttpStatus.BAD_REQUEST);
    }
}
