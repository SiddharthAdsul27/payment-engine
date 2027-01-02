package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class JournalValidator {
    static final int MAX_IDEMPOTENCY_KEY_LENGTH=128;

    Optional<String> validate(PostJournalCommand command){
        if (command == null) {
            return Optional.of("Journal command must not be null");
        }
        String key=command.idempotencyKey();
        if (key.isBlank()) {
            return Optional.of("Idempotency key must not be blank");
        }
        if (key.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            return Optional.of("Idempotency key exceeds max length of " + MAX_IDEMPOTENCY_KEY_LENGTH);
        }
        if (command.type() != JournalType.FUNDING && command.uetr() == null) {
            return Optional.of("UETR is required for journal type " + command.type());
        }
        if (command.lines().size() < 2) {
            return Optional.of("Journal must contain at least 2 lines");
        }

        Money debitTotal = Money.ZERO;
        Money creditTotal = Money.ZERO;
        Set<AccountNo> debitAccounts = new HashSet<>();
        Set<AccountNo> creditAccounts = new HashSet<>();

        for(PostingLine line: command.lines()){
            if (!line.amount().isPositive()) {
                return Optional.of("Posting line amount must be strictly positive: " + line.amount());
            }

            if(line.direction()==EntryDirection.DEBIT){
                debitAccounts.add(line.accountNo());
                try{
                    debitTotal=debitTotal.add(line.amount());
                }
                catch (IllegalArgumentException e){
                    return Optional.of("Total debit amount exceeds INR NUMERIC(19, 2) precision");
                }
            }
            else{
                creditAccounts.add(line.accountNo());
                try {
                    creditTotal = creditTotal.add(line.amount());
                } catch (IllegalArgumentException e) {
                    return Optional.of("Total credit amount exceeds INR NUMERIC(19, 2) precision");
                }
            }

            if (debitAccounts.contains(line.accountNo()) && creditAccounts.contains(line.accountNo())) {
                return Optional.of("Self-transfer on the same account is not allowed: " + line.accountNo());
            }
        }
        if (!debitTotal.equals(creditTotal)) {
            return Optional.of("Unbalanced journal: debits (%s) != credits (%s)"
                    .formatted(debitTotal, creditTotal));
        }
        return Optional.empty();
    }

    Optional<String> validateBatch(PostBatchCommand batch) {
        if (batch == null) {
            return Optional.of("Batch command must not be null");
        }
        if (batch.entries().isEmpty()) {
            return Optional.of("Batch must contain at least 1 settlement entry");
        }

        Set<String> seenKeys = new HashSet<>();
        Set<UUID> seenUetrs = new HashSet<>();

        for (PostJournalCommand entry : batch.entries()) {
            if (entry.type() != JournalType.SETTLEMENT) {
                return Optional.of("Batch entries must have type SETTLEMENT, found " + entry.type());
            }
            Optional<String> entryError = validate(entry);
            if (entryError.isPresent()) {
                return Optional.of("Invalid batch entry [%s]: %s"
                        .formatted(entry.uetr(), entryError.get()));
            }
            if (!seenKeys.add(entry.idempotencyKey())) {
                return Optional.of("Duplicate idempotency key in batch: " + entry.idempotencyKey());
            }
            if (!seenUetrs.add(entry.uetr())) {
                return Optional.of("Duplicate UETR in batch: " + entry.uetr());
            }
        }
        return Optional.empty();
    }
}
