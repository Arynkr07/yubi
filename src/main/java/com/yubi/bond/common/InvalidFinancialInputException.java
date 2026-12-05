package com.yubi.bond.common;

import org.springframework.http.HttpStatus;

public class InvalidFinancialInputException extends BondDomainException {

    public InvalidFinancialInputException(String message) {
        super("INVALID_FINANCIAL_INPUT", HttpStatus.BAD_REQUEST, message);
    }
}
