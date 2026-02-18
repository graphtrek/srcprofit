# ISSUE-062: IBKR Flex Cash Transactions Import

**Created**: 2026-02-18 (Session 62)
**Status**: CLOSED
**Priority**: MEDIUM
**Category**: Feature
**Blocking**: None

---

## Problem

SrcProfit imports three IBKR Flex reports (Trades, NAV, Open Positions) but has no support for the **Cash Transactions** report. Cash transactions include dividends, withholding tax, interest, and other cash events that are important for accurate P&L and income tracking.

---

## Root Cause

No `FlexCashTransactionEntity`, repository, service, or scheduled job existed for the `IBKR_FLEX_CASH_TRX` Flex query. The orchestration pattern (used for Open Positions) needed to be replicated for cash transactions.

---

## Approach

Follow the exact same pattern as `importFlexOpenPositions()`:

1. New `FlexCashTransactionEntity` with `transactionId` as natural key (unique per IBKR transaction)
2. New `FlexCashTransactionRepository` with upsert lookup + filter methods
3. New `FlexCashTransactionService.saveCSV()` with Commons CSV parsing and upsert logic
4. Flyway migration `V005` to create `FLEX_CASH_TRX` table
5. `FlexReportsService.importFlexCashTransactions()` orchestration method
6. `ScheduledJobsService` scheduled job (every 120 minutes, 1 minute initial delay)
7. `docker-compose.yaml` updated with `IBKR_FLEX_CASH_TRX_ID` env var for all 4 app containers

No instrument sync needed (cash transactions are not position data).

---

## Success Criteria

- [x] `FLEX_CASH_TRX` table created via Flyway V005 migration
- [x] CSV import parses all columns from `IBKR_FLEX_CASH_TRX` report
- [x] Upsert by `transactionId` (update if exists, insert if new)
- [x] Scheduled job runs every 120 minutes
- [x] Returns `"SKIPPED/0"` if `IBKR_FLEX_CASH_TRX_ID` env var not set
- [x] Audit trail in `FLEX_STATEMENT_RESPONSE` with `report_type = 'CASH_TRX'`
- [x] All existing tests pass (`./mvnw test` → BUILD SUCCESS)

---

## Acceptance Tests

```bash
# Verify compilation
./mvnw clean compile

# Verify all tests pass
./mvnw test

# After deployment, verify DB import
SELECT COUNT(*) FROM FLEX_CASH_TRX;
SELECT * FROM FLEX_STATEMENT_RESPONSE WHERE report_type = 'CASH_TRX';
```

---

## Files Changed

**Created:**
- `src/main/java/co/grtk/srcprofit/entity/FlexCashTransactionEntity.java`
- `src/main/java/co/grtk/srcprofit/repository/FlexCashTransactionRepository.java`
- `src/main/java/co/grtk/srcprofit/service/FlexCashTransactionService.java`
- `src/main/resources/db/migration/V005__Add_Flex_Cash_Transaction_Table.sql`

**Modified:**
- `src/main/java/co/grtk/srcprofit/service/FlexReportsService.java`
- `src/main/java/co/grtk/srcprofit/service/ScheduledJobsService.java`
- `docker-compose.yaml`

---

## Related Issues

- Related: ISSUE-039 (IBKR Flex Open Positions import — pattern followed)
- Related: ISSUE-003 (Flex reports automatic synchronization)
- Related: ISSUE-005 (Flex import monitoring fields)

---

## Notes

- Natural key: `transactionId` (IBKR `TransactionID` is globally unique per transaction)
- CSV datetime column is `"Date/Time"` (not `"DateTime"`) — verified against actual CSV file
- No deletion logic: cash transactions are immutable historical records (unlike open positions which delete orphans)
- Env var pattern: `IBKR_FLEX_CASH_TRX_ID` (no suffix for `app`, suffixed `1/2/3` for multi-tenant containers)
- **Completed**: 2026-02-18
