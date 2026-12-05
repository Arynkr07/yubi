package com.yubi.bond.common;

import org.springframework.http.HttpStatus;

public class BulkBatchLimitExceededException extends BondDomainException {

    public BulkBatchLimitExceededException(String message) {
        super("BULK_BATCH_LIMIT_EXCEEDED", HttpStatus.BAD_REQUEST, message);
    }
}
