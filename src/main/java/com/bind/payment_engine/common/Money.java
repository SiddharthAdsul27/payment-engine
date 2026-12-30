package com.bind.payment_engine.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final String CURRENCY = "INR";
    public static final int SCALE = 2;
    public static final int MAX_PRECISION = 19;
    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > SCALE) {
            throw new IllegalArgumentException(
                    "INR amount cannot have more than %d decimal places: %s"
                            .formatted(SCALE, amount.toPlainString()));
        }
        BigDecimal normalized = stripped.setScale(SCALE, RoundingMode.UNNECESSARY);
        if (normalized.precision() > MAX_PRECISION) {
            throw new IllegalArgumentException(
                    "INR amount exceeds NUMERIC(19, 2) precision: %s"
                            .formatted(normalized.toPlainString()));
        }
        amount = normalized;
    }

    public static Money of(BigDecimal amount) {
        return new Money(amount);
    }

    public static Money of(String amount) {
        Objects.requireNonNull(amount, "amount string must not be null");
        return new Money(new BigDecimal(amount.trim()));
    }

    public static Money ofPaise(long paise) {
        return new Money(BigDecimal.valueOf(paise, SCALE));
    }

    public Money add(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        return new Money(this.amount.add(other.amount));
    }

    public Money subtract(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        return new Money(this.amount.subtract(other.amount));
    }

    public Money negate() {
        return new Money(this.amount.negate());
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    @Override
    public int compareTo(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        return this.amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return CURRENCY + " " + amount.toPlainString();
    }
}
