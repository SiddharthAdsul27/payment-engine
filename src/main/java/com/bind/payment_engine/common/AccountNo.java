package com.bind.payment_engine.common;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record AccountNo(String value) {

    public static final int MAX_LENGTH = 34;
    private static final Pattern CANONICAL_PATTERN = Pattern.compile("^[A-Z0-9-]{1,34}$");

    public AccountNo {
        Objects.requireNonNull(value, "account number must not be null");
        if (!CANONICAL_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Account number must be 1-%d uppercase alphanumeric or hyphen characters"
                            .formatted(MAX_LENGTH));
        }
    }

    public static AccountNo of(String canonical) {
        return new AccountNo(canonical);
    }

    public static AccountNo normalise(String raw) {
        Objects.requireNonNull(raw, "account number must not be null");
        return new AccountNo(raw.trim().toUpperCase(Locale.ROOT));
    }

    public String masked() {
        if (value.length() <= 4) {
            return "****";
        }
        return "****" + value.substring(value.length() - 4);
    }

    @Override
    public String toString() {
        return masked();
    }
}
