
INSERT INTO account (id, account_no, currency, status, account_type)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'SYS-INR-FUNDING',
    'INR',
    'ACTIVE',
    'SYSTEM'
)
ON CONFLICT (account_no) DO NOTHING;

INSERT INTO account_balance (account_id, balance, allow_negative, version)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    0.00,
    TRUE,
    0
)
ON CONFLICT (account_id) DO NOTHING;