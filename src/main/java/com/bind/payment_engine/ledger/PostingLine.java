package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;

import java.util.Objects;

public record PostingLine (
        AccountNo accountNo,
        EntryDirection direction,
        Money amount
){
    public PostingLine {
        Objects.requireNonNull(accountNo, "accountNo must not be null");
        Objects.requireNonNull(direction, "direction must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }
}
