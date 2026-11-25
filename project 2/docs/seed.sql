-- ============================================================================
-- Seed data for PostgreSQL query plan analysis
-- Volume: 1,000 customers, 2,000 credit accounts, 200,000 invoices
-- Account 1 contains 10,000 invoices to test deep pagination (OFFSET 5000)
-- ============================================================================

TRUNCATE TABLE payment, invoice, credit_account, customer RESTART IDENTITY CASCADE;

-- 1. Insert 1,000 customers
INSERT INTO customer (name, email, created_at)
SELECT
    'Customer ' || i,
    'customer_' || i || '@example.com',
    NOW() - (i || ' hours')::INTERVAL
FROM generate_series(1, 1000) AS i;

-- 2. Insert 2,000 credit accounts
INSERT INTO credit_account (customer_id, account_number, credit_limit, outstanding_balance, status, version)
SELECT
    ((i - 1) % 1000) + 1,
    'ACC-' || LPAD(i::text, 6, '0'),
    500000.00,
    50000.00,
    'ACTIVE',
    0
FROM generate_series(1, 2000) AS i;

-- 3. Insert 200,000 invoices:
-- Account 1 receives 10,000 invoices to support deep offset benchmarking (OFFSET 5000 LIMIT 20)
-- Remaining 190,000 invoices are distributed across accounts 2 to 2000 (100 invoices each)

-- First 10,000 invoices for Account 1
INSERT INTO invoice (account_id, invoice_number, amount, outstanding_amount, issue_date, due_date, status, version)
SELECT
    1,
    'INV-ACC1-' || LPAD(i::text, 6, '0'),
    100.00,
    100.00,
    CURRENT_DATE - ((10000 - i) || ' hours')::INTERVAL,
    CURRENT_DATE - ((5000 - i) || ' hours')::INTERVAL,
    'OPEN',
    0
FROM generate_series(1, 10000) AS i;

-- Remaining 190,000 invoices distributed across accounts 2..2000 (100 per account)
INSERT INTO invoice (account_id, invoice_number, amount, outstanding_amount, issue_date, due_date, status, version)
SELECT
    ((i - 1) / 100) + 2,
    'INV-GEN-' || LPAD(i::text, 7, '0'),
    100.00,
    100.00,
    CURRENT_DATE - ((i % 100) || ' days')::INTERVAL,
    CURRENT_DATE + (((i % 100) - 30) || ' days')::INTERVAL,
    'OPEN',
    0
FROM generate_series(1, 190000) AS i;

-- 4. Analyze all tables to update optimizer statistics
ANALYZE customer;
ANALYZE credit_account;
ANALYZE invoice;
