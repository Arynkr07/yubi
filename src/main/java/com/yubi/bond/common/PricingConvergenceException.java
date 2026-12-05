package com.yubi.bond.common;

import org.springframework.http.HttpStatus;

public class PricingConvergenceException extends BondDomainException {

    public PricingConvergenceException(String message) {
        super("PRICING_CONVERGENCE_FAILURE", HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
