package com.bind.payment_engine.ledger;

import com.bind.payment_engine.common.AccountNo;
import com.bind.payment_engine.common.Money;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static com.bind.payment_engine.ledger.EntryDirection.CREDIT;
import static com.bind.payment_engine.ledger.EntryDirection.DEBIT;
import static com.bind.payment_engine.ledger.JournalType.FUNDING;
import static com.bind.payment_engine.ledger.JournalType.REVERSAL;
import static com.bind.payment_engine.ledger.JournalType.SETTLEMENT;
import static org.assertj.core.api.Assertions.assertThat;

class JournalValidatorTest {

    private final JournalValidator validator = new JournalValidator();
    private final AccountNo accA = AccountNo.of("IN-BANK-0001");
    private final AccountNo accB = AccountNo.of("IN-BANK-0002");
    private final AccountNo accC = AccountNo.of("IN-BANK-0003");

    @Test
    void acceptsValidSettlementAndFundingAndSplitPostings() {
        UUID uetr = UUID.randomUUID();
        PostJournalCommand settlement = new PostJournalCommand(
                "SETTLEMENT:" + uetr,
                uetr,
                SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.of("500.00")),
                        new PostingLine(accB, CREDIT, Money.of("500.00"))
                )
        );
        PostJournalCommand funding = new PostJournalCommand(
                "FUNDING:seed-1",
                null,
                FUNDING,
                List.of(
                        new PostingLine(AccountNo.of("SYS-INR-FUNDING"), DEBIT, Money.of("1000.00")),
                        new PostingLine(accA, CREDIT, Money.of("1000.00"))
                )
        );
        PostJournalCommand split = new PostJournalCommand(
                "SETTLEMENT:" + UUID.randomUUID(),
                UUID.randomUUID(),
                SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.of("100.00")),
                        new PostingLine(accB, CREDIT, Money.of("60.00")),
                        new PostingLine(accC, CREDIT, Money.of("40.00"))
                )
        );

        assertThat(validator.validate(settlement)).isEmpty();
        assertThat(validator.validate(funding)).isEmpty();
        assertThat(validator.validate(split)).isEmpty();
    }

    @Test
    void rejectsInvalidKeysAndMissingUetr() {
        List<PostingLine> balanced = List.of(
                new PostingLine(accA, DEBIT, Money.of("10.00")),
                new PostingLine(accB, CREDIT, Money.of("10.00"))
        );

        assertThat(validator.validate(new PostJournalCommand("   ", UUID.randomUUID(), SETTLEMENT, balanced)))
                .isPresent();
        assertThat(validator.validate(new PostJournalCommand("K".repeat(129), UUID.randomUUID(), SETTLEMENT, balanced)))
                .isPresent();
        assertThat(validator.validate(new PostJournalCommand("SETTLEMENT:1", null, SETTLEMENT, balanced)))
                .isPresent();
        assertThat(validator.validate(new PostJournalCommand("REVERSAL:1", null, REVERSAL, balanced)))
                .isPresent();
    }

    @Test
    void rejectsSingleLineNonPositiveUnbalancedAndSelfTransfers() {
        UUID uetr = UUID.randomUUID();

        assertThat(validator.validate(new PostJournalCommand(
                "K1", uetr, SETTLEMENT,
                List.of(new PostingLine(accA, DEBIT, Money.of("10.00")))
        ))).isPresent();

        assertThat(validator.validate(new PostJournalCommand(
                "K2", uetr, SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.ZERO),
                        new PostingLine(accB, CREDIT, Money.ZERO)
                )
        ))).isPresent();

        assertThat(validator.validate(new PostJournalCommand(
                "K3", uetr, SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.of("-10.00")),
                        new PostingLine(accB, CREDIT, Money.of("-10.00"))
                )
        ))).isPresent();

        assertThat(validator.validate(new PostJournalCommand(
                "K4", uetr, SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.of("100.00")),
                        new PostingLine(accB, CREDIT, Money.of("99.99"))
                )
        ))).isPresent();

        assertThat(validator.validate(new PostJournalCommand(
                "K5", uetr, SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, Money.of("100.00")),
                        new PostingLine(accA, CREDIT, Money.of("50.00")),
                        new PostingLine(accB, CREDIT, Money.of("50.00"))
                )
        ))).isPresent();
    }

    @Test
    void rejectsTotalPrecisionOverflow() {
        Money nearMax = Money.of("99999999999999999.00");
        PostJournalCommand overflow = new PostJournalCommand(
                "K-OVERFLOW",
                UUID.randomUUID(),
                SETTLEMENT,
                List.of(
                        new PostingLine(accA, DEBIT, nearMax),
                        new PostingLine(accB, DEBIT, nearMax),
                        new PostingLine(accC, CREDIT, Money.of("1.00"))
                )
        );

        assertThat(validator.validate(overflow)).isPresent();
    }

    @Test
    void acceptsThreeBankCircularGridlockBatch() {
        PostBatchCommand cycle = new PostBatchCommand(
                UUID.randomUUID(),
                List.of(
                        settlement(accA, accB, "100.00"),
                        settlement(accB, accC, "100.00"),
                        settlement(accC, accA, "100.00")
                )
        );

        assertThat(validator.validateBatch(cycle)).isEmpty();
    }

    @Test
    void rejectsEmptyNonSettlementAndDuplicateBatchEntries() {
        UUID batchId = UUID.randomUUID();
        PostJournalCommand valid = settlement(accA, accB, "50.00");

        assertThat(validator.validateBatch(new PostBatchCommand(batchId, List.of()))).isPresent();

        PostJournalCommand fundingEntry = new PostJournalCommand(
                "FUNDING:x", null, FUNDING,
                List.of(
                        new PostingLine(AccountNo.of("SYS-INR-FUNDING"), DEBIT, Money.of("50.00")),
                        new PostingLine(accA, CREDIT, Money.of("50.00"))
                )
        );
        assertThat(validator.validateBatch(new PostBatchCommand(batchId, List.of(fundingEntry)))).isPresent();

        PostJournalCommand duplicateUetr = new PostJournalCommand(
                "SETTLEMENT:other-key", valid.uetr(), SETTLEMENT, valid.lines());
        assertThat(validator.validateBatch(new PostBatchCommand(batchId, List.of(valid, duplicateUetr))))
                .isPresent();

        PostJournalCommand duplicateKey = new PostJournalCommand(
                valid.idempotencyKey(), UUID.randomUUID(), SETTLEMENT, valid.lines());
        assertThat(validator.validateBatch(new PostBatchCommand(batchId, List.of(valid, duplicateKey))))
                .isPresent();
    }

    private PostJournalCommand settlement(AccountNo debtor, AccountNo creditor, String amount) {
        UUID uetr = UUID.randomUUID();
        Money money = Money.of(amount);
        return new PostJournalCommand(
                "SETTLEMENT:" + uetr,
                uetr,
                SETTLEMENT,
                List.of(
                        new PostingLine(debtor, DEBIT, money),
                        new PostingLine(creditor, CREDIT, money)
                )
        );
    }
}