package com.yubi.bond.common;

import org.springframework.http.HttpStatus;

public abstract class BondDomainException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;

    protected BondDomainException(String errorCode, HttpStatus httpStatus, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
