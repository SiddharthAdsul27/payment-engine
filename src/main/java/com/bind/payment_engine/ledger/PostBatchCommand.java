package com.bind.payment_engine.ledger;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PostBatchCommand(
        UUID batchId,
        List<PostJournalCommand> entries
) {
    public PostBatchCommand {
        Objects.requireNonNull(batchId, "batchId must not be null");
        Objects.requireNonNull(entries, "entries must not be null");
        entries = List.copyOf(entries);
    }
}