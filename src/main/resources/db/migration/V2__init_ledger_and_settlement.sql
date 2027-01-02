
CREATE TABLE account (
    id           UUID         PRIMARY KEY,
    account_no   VARCHAR(34)  NOT NULL UNIQUE,
    currency     CHAR(3)      NOT NULL DEFAULT 'INR',
    status       VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    account_type VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_account_currency CHECK (currency = 'INR'),
    CONSTRAINT chk_account_status   CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    CONSTRAINT chk_account_type     CHECK (account_type IN ('CUSTOMER', 'SYSTEM', 'BANK_SETTLEMENT'))
);

CREATE TABLE account_balance (
    account_id     UUID            PRIMARY KEY REFERENCES account(id) ON DELETE RESTRICT,
    balance        NUMERIC(19, 2)  NOT NULL DEFAULT 0.00,
    allow_negative BOOLEAN         NOT NULL DEFAULT FALSE,
    version        BIGINT          NOT NULL DEFAULT 0,
    updated_at     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_account_balance_solvency CHECK (allow_negative = TRUE OR balance >= 0.00),
    CONSTRAINT chk_account_balance_version  CHECK (version >= 0)
);

CREATE TABLE journal (
    id              UUID         PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    uetr            UUID         NULL,
    batch_id        UUID         NULL,
    type            VARCHAR(20)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_journal_uetr_type     UNIQUE (uetr, type),
    CONSTRAINT chk_journal_type         CHECK (type IN ('SETTLEMENT', 'REVERSAL', 'FUNDING')),
    CONSTRAINT chk_journal_uetr_present CHECK (type = 'FUNDING' OR uetr IS NOT NULL)
);

CREATE INDEX idx_journal_batch_id
    ON journal (batch_id)
    WHERE batch_id IS NOT NULL;

CREATE TABLE journal_line (
    id         UUID            PRIMARY KEY,
    journal_id UUID            NOT NULL REFERENCES journal(id) ON DELETE RESTRICT,
    account_id UUID            NOT NULL REFERENCES account(id) ON DELETE RESTRICT,
    direction  VARCHAR(6)      NOT NULL,
    amount     NUMERIC(19, 2)  NOT NULL,
    created_at TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_journal_line_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_journal_line_amount    CHECK (amount > 0.00)
);

CREATE INDEX idx_journal_line_journal_id ON journal_line (journal_id);
CREATE INDEX idx_journal_line_account_id ON journal_line (account_id);

CREATE TABLE payment (
    uetr             UUID            PRIMARY KEY,
    payload_hash     VARCHAR(64)     NOT NULL,
    status           VARCHAR(16)     NOT NULL,
    amount           NUMERIC(19, 2)  NOT NULL,
    currency         CHAR(3)         NOT NULL DEFAULT 'INR',
    debtor_acc       VARCHAR(34)     NOT NULL,
    creditor_acc     VARCHAR(34)     NOT NULL,
    rejection_reason VARCHAR(16)     NULL,
    created_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_payment_status           CHECK (status IN ('RECEIVED', 'SCREENING', 'HELD', 'CLEARED', 'SETTLED', 'REJECTED')),
    CONSTRAINT chk_payment_amount           CHECK (amount > 0.00),
    CONSTRAINT chk_payment_currency         CHECK (currency = 'INR'),
    CONSTRAINT chk_payment_rejection_reason CHECK (
        rejection_reason IS NULL OR rejection_reason IN ('AM04', 'AC01', 'AM05', 'RR04')
    ),
    CONSTRAINT chk_payment_rejection_state  CHECK (
        (status = 'REJECTED' AND rejection_reason IS NOT NULL)
        OR (status <> 'REJECTED' AND rejection_reason IS NULL)
    )
);

CREATE INDEX idx_payment_status ON payment (status);

CREATE TABLE outbox (
    id           UUID          PRIMARY KEY,
    topic        VARCHAR(128)  NOT NULL,
    message_key  VARCHAR(128)  NOT NULL,
    payload      TEXT          NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ   NULL
);

CREATE INDEX idx_outbox_unpublished
    ON outbox (created_at)
    WHERE published_at IS NULL;

CREATE TABLE inbox (
    consumer    VARCHAR(64)   NOT NULL,
    event_id    VARCHAR(128)  NOT NULL,
    received_at TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    PRIMARY KEY (consumer, event_id)
);

CREATE TABLE audit_log (
    id          UUID         PRIMARY KEY,
    actor       VARCHAR(64)  NOT NULL,
    action      VARCHAR(64)  NOT NULL,
    uetr        UUID         NULL,
    details     TEXT         NULL,
    recorded_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_log_uetr_time ON audit_log (uetr, recorded_at);



CREATE OR REPLACE FUNCTION prevent_append_only_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Table % is append-only; % operations are forbidden', TG_TABLE_NAME, TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_journal_append_only
    BEFORE UPDATE OR DELETE ON journal
    FOR EACH ROW
    EXECUTE FUNCTION prevent_append_only_mutation();

CREATE TRIGGER trg_journal_line_append_only
    BEFORE UPDATE OR DELETE ON journal_line
    FOR EACH ROW
    EXECUTE FUNCTION prevent_append_only_mutation();

CREATE TRIGGER trg_audit_log_append_only
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW
    EXECUTE FUNCTION prevent_append_only_mutation();


CREATE OR REPLACE FUNCTION assert_journal_balanced(p_journal_id UUID)
RETURNS VOID AS $$
DECLARE
    v_line_count INT;
    v_debit_sum  NUMERIC(19, 2);
    v_credit_sum NUMERIC(19, 2);
BEGIN
    SELECT
        COUNT(*),
        COALESCE(SUM(CASE WHEN direction = 'DEBIT'  THEN amount ELSE 0.00 END), 0.00),
        COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE 0.00 END), 0.00)
    INTO v_line_count, v_debit_sum, v_credit_sum
    FROM journal_line
    WHERE journal_id = p_journal_id;

    IF v_line_count < 2 THEN
        RAISE EXCEPTION 'Journal % must contain at least 2 lines (found %)', p_journal_id, v_line_count;
    END IF;

    IF v_debit_sum <> v_credit_sum THEN
        RAISE EXCEPTION 'Journal % is unbalanced: debits (%) <> credits (%)',
            p_journal_id, v_debit_sum, v_credit_sum;
    END IF;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION trg_fn_check_journal_header()
RETURNS TRIGGER AS $$
BEGIN
    PERFORM assert_journal_balanced(NEW.id);
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION trg_fn_check_journal_line()
RETURNS TRIGGER AS $$
BEGIN
    PERFORM assert_journal_balanced(NEW.journal_id);
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE CONSTRAINT TRIGGER trg_journal_balanced_on_header
    AFTER INSERT ON journal
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    EXECUTE FUNCTION trg_fn_check_journal_header();

CREATE CONSTRAINT TRIGGER trg_journal_balanced_on_line
    AFTER INSERT ON journal_line
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    EXECUTE FUNCTION trg_fn_check_journal_line();