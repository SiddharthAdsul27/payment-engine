package com.bind.payment_engine.ledger;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PostJournalCommand(
        String idempotencyKey,
        UUID uetr,
        JournalType type,
        List<PostingLine> lines
){
    public PostJournalCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        lines = List.copyOf(lines);
    }
}
