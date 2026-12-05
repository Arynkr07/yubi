package com.yubi.bond.common;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BondDomainException {

    public ResourceNotFoundException(String message) {
        super("RESOURCE_NOT_FOUND", HttpStatus.NOT_FOUND, message);
    }
}
