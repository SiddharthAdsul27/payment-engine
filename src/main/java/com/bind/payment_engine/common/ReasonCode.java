package com.bind.payment_engine.common;

public enum ReasonCode {
    AM04("Insufficient funds"),
    AC01("Incorrect account number"),
    AM05("Duplicate payment"),
    RR04("Regulatory reason");

    private final String description;

    ReasonCode(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}