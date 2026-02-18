-- V005: Add FLEX_CASH_TRX table for IBKR Cash Transactions Flex Report import

CREATE TABLE IF NOT EXISTS FLEX_CASH_TRX (
    id                          BIGSERIAL PRIMARY KEY,
    transaction_id              VARCHAR(50)  NOT NULL UNIQUE,
    account                     VARCHAR(50)  NOT NULL,
    account_alias               VARCHAR(100),
    currency                    VARCHAR(10)  NOT NULL,
    fx_rate_to_base             DOUBLE PRECISION,
    asset_class                 VARCHAR(20),
    sub_category                VARCHAR(50),
    symbol                      VARCHAR(50),
    description                 VARCHAR(500),
    conid                       BIGINT,
    security_id                 VARCHAR(50),
    security_id_type            VARCHAR(20),
    cusip                       VARCHAR(50),
    isin                        VARCHAR(50),
    figi                        VARCHAR(50),
    sedol                       VARCHAR(50),
    multiplier                  DOUBLE PRECISION,
    strike                      DOUBLE PRECISION,
    expiration_date             DATE,
    put_call                    VARCHAR(1),
    principal_adjust_factor     DOUBLE PRECISION,
    report_date                 DATE,
    date_time                   TIMESTAMP,
    amount                      DOUBLE PRECISION NOT NULL,
    type                        VARCHAR(100) NOT NULL,
    trade_id                    VARCHAR(50),
    order_id                    VARCHAR(50),
    listing_exchange            VARCHAR(50),
    underlying_conid            BIGINT,
    underlying_symbol           VARCHAR(50),
    underlying_security_id      VARCHAR(50),
    underlying_listing_exchange VARCHAR(50),
    issuer                      VARCHAR(200),
    code                        VARCHAR(50),
    level_of_detail             VARCHAR(50),
    updated_at                  TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS fct_transaction_id_idx ON FLEX_CASH_TRX (transaction_id);
CREATE INDEX IF NOT EXISTS fct_account_idx ON FLEX_CASH_TRX (account);
CREATE INDEX IF NOT EXISTS fct_report_date_idx ON FLEX_CASH_TRX (report_date);
CREATE INDEX IF NOT EXISTS fct_type_idx ON FLEX_CASH_TRX (type);
