package com.bind.payment_engine.common;

public enum PaymentStatus {
    RECEIVED,
    SCREENING,
    HELD,
    CLEARED,
    SETTLED,
    REJECTED;

    public boolean isTerminal() {
        return this == SETTLED || this == REJECTED;
    }
}