-- Allow fractional share quantities (e.g. ETHA 66.6667) in OPEN_POSITION.
-- Previously INTEGER; fractional quantities made the Flex open positions import fail and roll back.
-- Apply manually (no Flyway/Liquibase).

ALTER TABLE OPEN_POSITION ALTER COLUMN quantity TYPE NUMERIC(19,6);
