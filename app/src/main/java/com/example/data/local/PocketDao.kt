package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PocketDao {

    // Wallets (6 accounts ordered cleanly)
    @Query(
        """
        SELECT * FROM wallets ORDER BY CASE id
            WHEN 'cash' THEN 0
            WHEN 'bkash' THEN 1
            WHEN 'nagad' THEN 2
            WHEN 'bank' THEN 3
            WHEN 'savings' THEN 4
            ELSE 5
        END
        """
    )
    fun observeWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets")
    suspend fun getWalletsOnce(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :walletId LIMIT 1")
    suspend fun getWalletById(walletId: String): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallets(wallets: List<WalletEntity>)

    @Query("UPDATE wallets SET balance = balance + :delta WHERE id = :walletId")
    suspend fun adjustWalletBalance(walletId: String, delta: Double)

    @Query("UPDATE wallets SET balance = :balance WHERE id = :walletId")
    suspend fun setWalletBalance(walletId: String, balance: Double)

    @Query("DELETE FROM wallets")
    suspend fun clearWallets()

    // Transactions
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    fun observeActiveTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    fun observeTrashTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    suspend fun getActiveTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    suspend fun getTrashTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteTransaction(id: Long, deletedAt: Long)

    @Query("UPDATE transactions SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreTransaction(id: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun permanentlyDeleteTransaction(id: Long)

    @Query("DELETE FROM transactions WHERE isDeleted = 1")
    suspend fun emptyTrashTransactions()

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    // People Ledger & Repayments
    @Query("SELECT * FROM people_ledger WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    fun observeActivePeopleEntries(): Flow<List<PeopleEntryEntity>>

    @Query("SELECT * FROM people_ledger WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    fun observeTrashPeopleEntries(): Flow<List<PeopleEntryEntity>>

    @Query("SELECT * FROM people_ledger WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    suspend fun getActivePeopleEntriesOnce(): List<PeopleEntryEntity>

    @Query("SELECT * FROM people_ledger WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    suspend fun getTrashPeopleEntriesOnce(): List<PeopleEntryEntity>

    @Query("SELECT * FROM people_ledger WHERE id = :id LIMIT 1")
    suspend fun getPeopleEntryById(id: Long): PeopleEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeopleEntry(entry: PeopleEntryEntity): Long

    @Update
    suspend fun updatePeopleEntry(entry: PeopleEntryEntity)

    @Query("UPDATE people_ledger SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeletePeopleEntry(id: Long, deletedAt: Long)

    @Query("UPDATE people_ledger SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restorePeopleEntry(id: Long)

    @Query("DELETE FROM people_ledger WHERE id = :id")
    suspend fun permanentlyDeletePeopleEntry(id: Long)

    @Query("DELETE FROM people_ledger WHERE isDeleted = 1")
    suspend fun emptyTrashPeopleEntries()

    @Query("DELETE FROM people_ledger")
    suspend fun clearPeopleEntries()

    // People Repayments
    @Query("SELECT * FROM people_repayments ORDER BY timestampMillis ASC")
    fun observeAllRepayments(): Flow<List<PeopleRepaymentEntity>>

    @Query("SELECT * FROM people_repayments ORDER BY timestampMillis ASC")
    suspend fun getAllRepaymentsOnce(): List<PeopleRepaymentEntity>

    @Query("SELECT * FROM people_repayments WHERE peopleEntryId = :entryId ORDER BY timestampMillis ASC")
    suspend fun getRepaymentsForEntryOnce(entryId: Long): List<PeopleRepaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepayment(repayment: PeopleRepaymentEntity): Long

    @Update
    suspend fun updateRepayment(repayment: PeopleRepaymentEntity)

    @Query("DELETE FROM people_repayments WHERE id = :id")
    suspend fun deleteRepayment(id: Long)

    @Query("DELETE FROM people_repayments WHERE peopleEntryId = :entryId")
    suspend fun deleteRepaymentsForEntry(entryId: Long)

    @Query("DELETE FROM people_repayments")
    suspend fun clearAllRepayments()

    // Commute Logs
    @Query("SELECT * FROM commute_logs WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    fun observeActiveCommuteLogs(): Flow<List<CommuteLogEntity>>

    @Query("SELECT * FROM commute_logs WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    fun observeTrashCommuteLogs(): Flow<List<CommuteLogEntity>>

    @Query("SELECT * FROM commute_logs WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    suspend fun getActiveCommuteLogsOnce(): List<CommuteLogEntity>

    @Query("SELECT * FROM commute_logs WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    suspend fun getTrashCommuteLogsOnce(): List<CommuteLogEntity>

    @Query("SELECT * FROM commute_logs WHERE id = :id LIMIT 1")
    suspend fun getCommuteLogById(id: Long): CommuteLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommuteLog(log: CommuteLogEntity): Long

    @Update
    suspend fun updateCommuteLog(log: CommuteLogEntity)

    @Query("UPDATE commute_logs SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteCommuteLog(id: Long, deletedAt: Long)

    @Query("UPDATE commute_logs SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreCommuteLog(id: Long)

    @Query("DELETE FROM commute_logs WHERE id = :id")
    suspend fun permanentlyDeleteCommuteLog(id: Long)

    @Query("DELETE FROM commute_logs WHERE isDeleted = 1")
    suspend fun emptyTrashCommuteLogs()

    @Query("DELETE FROM commute_logs")
    suspend fun clearCommuteLogs()

    // Vault Activity
    @Query("SELECT * FROM vault_activity WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    fun observeActiveVaultActivity(): Flow<List<VaultActivityEntity>>

    @Query("SELECT * FROM vault_activity WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    fun observeTrashVaultActivity(): Flow<List<VaultActivityEntity>>

    @Query("SELECT * FROM vault_activity WHERE isDeleted = 0 ORDER BY timestampMillis DESC")
    suspend fun getActiveVaultActivityOnce(): List<VaultActivityEntity>

    @Query("SELECT * FROM vault_activity WHERE isDeleted = 1 ORDER BY COALESCE(deletedAt, timestampMillis) DESC")
    suspend fun getTrashVaultActivityOnce(): List<VaultActivityEntity>

    @Query("SELECT * FROM vault_activity WHERE id = :id LIMIT 1")
    suspend fun getVaultActivityById(id: Long): VaultActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultActivity(activity: VaultActivityEntity): Long

    @Query("UPDATE vault_activity SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteVaultActivity(id: Long, deletedAt: Long)

    @Query("UPDATE vault_activity SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreVaultActivity(id: Long)

    @Query("DELETE FROM vault_activity WHERE id = :id")
    suspend fun permanentlyDeleteVaultActivity(id: Long)

    @Query("DELETE FROM vault_activity WHERE isDeleted = 1")
    suspend fun emptyTrashVaultActivity()

    @Query("DELETE FROM vault_activity")
    suspend fun clearVaultActivity()

    // AI Chat Messages
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestampMillis ASC")
    fun observeAiChatMessages(): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages ORDER BY timestampMillis ASC")
    suspend fun getAiChatMessagesOnce(): List<AiChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiChatMessage(message: AiChatMessageEntity): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAiChatMessages()

    // Import Dedupe, Linked Sync & Atomic Batch Undo
    @Query("SELECT fingerprint FROM transactions WHERE fingerprint != '' AND isDeleted = 0")
    suspend fun getActiveTransactionFingerprints(): List<String>

    @Query("SELECT fingerprint FROM people_ledger WHERE fingerprint != '' AND isDeleted = 0")
    suspend fun getActivePeopleFingerprints(): List<String>

    @Query("SELECT fingerprint FROM commute_logs WHERE fingerprint != '' AND isDeleted = 0")
    suspend fun getActiveCommuteFingerprints(): List<String>

    @Query("SELECT fingerprint FROM vault_activity WHERE fingerprint != '' AND isDeleted = 0")
    suspend fun getActiveVaultFingerprints(): List<String>

    @Query("SELECT * FROM commute_logs WHERE linkedTransactionId = :txId LIMIT 1")
    suspend fun getCommuteByLinkedTxId(txId: Long): CommuteLogEntity?

    @Query("SELECT * FROM transactions WHERE importBatchId = :batchId")
    suspend fun getTransactionsByImportBatch(batchId: String): List<TransactionEntity>

    @Query("SELECT * FROM people_ledger WHERE importBatchId = :batchId")
    suspend fun getPeopleByImportBatch(batchId: String): List<PeopleEntryEntity>

    @Query("SELECT * FROM commute_logs WHERE importBatchId = :batchId")
    suspend fun getCommutesByImportBatch(batchId: String): List<CommuteLogEntity>

    @Query("SELECT * FROM vault_activity WHERE importBatchId = :batchId")
    suspend fun getVaultActivitiesByImportBatch(batchId: String): List<VaultActivityEntity>

    @Query("DELETE FROM transactions WHERE importBatchId = :batchId")
    suspend fun deleteTransactionsByImportBatch(batchId: String)

    @Query("DELETE FROM people_ledger WHERE importBatchId = :batchId")
    suspend fun deletePeopleByImportBatch(batchId: String)

    @Query("DELETE FROM commute_logs WHERE importBatchId = :batchId")
    suspend fun deleteCommutesByImportBatch(batchId: String)

    @Query("DELETE FROM vault_activity WHERE importBatchId = :batchId")
    suspend fun deleteVaultActivitiesByImportBatch(batchId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportBatch(batch: ImportBatchEntity)

    @Query("SELECT * FROM import_batches WHERE batchId = :batchId LIMIT 1")
    suspend fun getImportBatchById(batchId: String): ImportBatchEntity?

    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC")
    fun observeImportBatches(): Flow<List<ImportBatchEntity>>

    @Query("UPDATE import_batches SET isUndone = 1 WHERE batchId = :batchId")
    suspend fun markImportBatchUndone(batchId: String)

    @Query("DELETE FROM import_batches")
    suspend fun clearImportBatches()
}
