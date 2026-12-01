-- Banking System schema (H2). Mirrors the class diagram:
--   User -> Customer / Staff(Teller, Admin), Account (Savings/Investment/Cheque) 1..* per Customer,
--   Transaction 0..* per Account, AccountRequest (pending approval), interest_log (no double payment).

CREATE SEQUENCE IF NOT EXISTS customer_seq START WITH 1001;
CREATE SEQUENCE IF NOT EXISTS staff_seq START WITH 1;
CREATE SEQUENCE IF NOT EXISTS account_seq START WITH 1000000001;

CREATE TABLE IF NOT EXISTS users (
                                     user_id        INT AUTO_INCREMENT PRIMARY KEY,
                                     username_hash  VARCHAR(64)  NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(10)  NOT NULL CHECK (role IN ('CUSTOMER', 'TELLER', 'ADMIN'))
    );

CREATE TABLE IF NOT EXISTS customers (
                                         customer_id     VARCHAR(12)  PRIMARY KEY,
    user_id         INT          NOT NULL UNIQUE REFERENCES users(user_id),
    first_name      VARCHAR(60)  NOT NULL,
    surname         VARCHAR(60)  NOT NULL,
    address         VARCHAR(200) NOT NULL,
    phone           VARCHAR(20)  NOT NULL,
    id_number       VARCHAR(20)  NOT NULL UNIQUE,
    company_name    VARCHAR(100) NOT NULL DEFAULT '',
    company_address VARCHAR(200) NOT NULL DEFAULT ''
    );

CREATE TABLE IF NOT EXISTS staff (
                                     staff_id   VARCHAR(12)  PRIMARY KEY,
    user_id    INT          NOT NULL UNIQUE REFERENCES users(user_id),
    full_name  VARCHAR(100) NOT NULL,
    role       VARCHAR(10)  NOT NULL CHECK (role IN ('TELLER', 'ADMIN'))
    );

CREATE TABLE IF NOT EXISTS accounts (
                                        account_number   VARCHAR(12)   PRIMARY KEY,
    customer_id      VARCHAR(12)   NOT NULL REFERENCES customers(customer_id),
    account_type     VARCHAR(12)   NOT NULL CHECK (account_type IN ('SAVINGS', 'INVESTMENT', 'CHEQUE')),
    balance          DECIMAL(15,2) NOT NULL,
    date_opened      DATE          NOT NULL,
    branch           VARCHAR(60)   NOT NULL,
    employer_name    VARCHAR(100)  NOT NULL DEFAULT '',
    employer_address VARCHAR(200)  NOT NULL DEFAULT '',
    overdraft_limit  DECIMAL(15,2) NOT NULL DEFAULT 0
    );

CREATE INDEX IF NOT EXISTS idx_accounts_customer ON accounts(customer_id);

CREATE TABLE IF NOT EXISTS transactions (
                                            seq             BIGINT AUTO_INCREMENT,
                                            transaction_id  VARCHAR(36)   PRIMARY KEY,
    account_number  VARCHAR(12)   NOT NULL REFERENCES accounts(account_number),
    tx_type         VARCHAR(12)   NOT NULL CHECK (tx_type IN ('DEPOSIT', 'WITHDRAWAL', 'INTEREST')),
    amount          DECIMAL(15,2) NOT NULL CHECK (amount > 0),
    balance_after   DECIMAL(15,2) NOT NULL,
    tx_time         TIMESTAMP     NOT NULL,
    note            VARCHAR(200)  NOT NULL DEFAULT ''
    );

CREATE INDEX IF NOT EXISTS idx_transactions_account ON transactions(account_number, seq);

CREATE TABLE IF NOT EXISTS account_requests (
                                                request_id       INT AUTO_INCREMENT PRIMARY KEY,
                                                customer_id      VARCHAR(12)   NOT NULL REFERENCES customers(customer_id),
    account_type     VARCHAR(12)   NOT NULL,
    initial_deposit  DECIMAL(15,2) NOT NULL,
    employer_name    VARCHAR(100)  NOT NULL DEFAULT '',
    employer_address VARCHAR(200)  NOT NULL DEFAULT '',
    status           VARCHAR(10)   NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    requested_at     TIMESTAMP     NOT NULL,
    reviewed_by      VARCHAR(12),
    reviewed_at      TIMESTAMP,
    reason           VARCHAR(200)  NOT NULL DEFAULT ''
    );

CREATE TABLE IF NOT EXISTS interest_log (
                                            account_number  VARCHAR(12) NOT NULL REFERENCES accounts(account_number),
    period          VARCHAR(7)  NOT NULL,
    PRIMARY KEY (account_number, period)
    );