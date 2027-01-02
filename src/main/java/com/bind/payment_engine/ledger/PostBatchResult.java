package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public sealed interface PostBatchResult permits
        PostBatchResult.Posted,
        PostBatchResult.AlreadyPosted,
        PostBatchResult.InsufficientFunds,
        PostBatchResult.AccountNotFound,
        PostBatchResult.AccountNotActive,
        PostBatchResult.InvalidEntry {

    record Posted(UUID batchId, Map<UUID, UUID> journalIdsByUetr) implements PostBatchResult {
        public Posted {
            Objects.requireNonNull(batchId, "batchId must not be null");
            journalIdsByUetr = Map.copyOf(
                    Objects.requireNonNull(journalIdsByUetr, "journalIdsByUetr must not be null"));
        }
    }

    record AlreadyPosted(UUID uetr, UUID existingJournalId) implements PostBatchResult {}

    record InsufficientFunds(AccountNo accountNo, Money requiredNetDebit, Money available) implements PostBatchResult {}

    record AccountNotFound(AccountNo accountNo) implements PostBatchResult {}

    record AccountNotActive(AccountNo accountNo, AccountStatus status) implements PostBatchResult {}

    record InvalidEntry(String reason) implements PostBatchResult {}
}