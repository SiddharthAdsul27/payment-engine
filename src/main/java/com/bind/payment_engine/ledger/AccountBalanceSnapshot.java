package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;

import java.util.Objects;

public record AccountBalanceSnapshot(
        AccountNo accountNo,
        Money balance,
        AccountStatus status,
        long version
) {
    public AccountBalanceSnapshot{
        Objects.requireNonNull(accountNo, "accountNo must not be null");
        Objects.requireNonNull(balance, "balance must not be null");
        Objects.requireNonNull(status, "status must not be null");
    }
}
