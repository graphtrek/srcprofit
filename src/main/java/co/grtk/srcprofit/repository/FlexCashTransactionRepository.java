package co.grtk.srcprofit.repository;

import co.grtk.srcprofit.entity.FlexCashTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Repository for FlexCashTransactionEntity - IBKR Flex Report cash transactions.
 *
 * @see FlexCashTransactionEntity for entity structure
 * @see co.grtk.srcprofit.service.FlexCashTransactionService for CSV parsing and persistence logic
 */
@Repository
public interface FlexCashTransactionRepository extends JpaRepository<FlexCashTransactionEntity, Long> {

    /**
     * Upsert lookup: Find transaction by transactionId.
     *
     * Returns the existing transaction if found, allowing saveCSV() to update it.
     * Returns null if transaction doesn't exist, triggering a new insert.
     *
     * @param transactionId the IBKR TransactionID
     * @return existing entity or null
     */
    FlexCashTransactionEntity findByTransactionId(String transactionId);

    /**
     * Find all transactions for a specific account.
     *
     * @param account the IBKR account identifier
     * @return list of transactions for the account
     */
    List<FlexCashTransactionEntity> findByAccount(String account);

    /**
     * Find all transactions for a specific report date.
     *
     * @param reportDate the report date to filter by
     * @return list of transactions for the report date
     */
    List<FlexCashTransactionEntity> findByReportDate(LocalDate reportDate);

    /**
     * Find all transactions of a specific type.
     *
     * @param type the transaction type (e.g., "Dividends", "Withholding Tax")
     * @return list of transactions of the specified type
     */
    List<FlexCashTransactionEntity> findByType(String type);
}
