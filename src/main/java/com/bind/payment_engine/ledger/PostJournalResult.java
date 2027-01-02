package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;

import java.util.UUID;

public sealed interface PostJournalResult permits
        PostJournalResult.Posted,
        PostJournalResult.AlreadyPosted,
        PostJournalResult.InsufficientFunds,
        PostJournalResult.AccountNotFound,
        PostJournalResult.AccountNotActive,
        PostJournalResult.InvalidEntry {

    record Posted(UUID journalId) implements PostJournalResult {}

    record AlreadyPosted(UUID journalId) implements PostJournalResult {}

    record InsufficientFunds(AccountNo accountNo, Money requested, Money available) implements PostJournalResult {}

    record AccountNotFound(AccountNo accountNo) implements PostJournalResult {}

    record AccountNotActive(AccountNo accountNo, AccountStatus status) implements PostJournalResult {}

    record InvalidEntry(String reason) implements PostJournalResult {}
}
