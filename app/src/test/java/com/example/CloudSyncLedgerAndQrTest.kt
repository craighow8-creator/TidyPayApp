package com.example

import com.example.data.ChildProfile
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.cloud.LedgerTransactionIds
import com.example.data.cloud.QrCodeMatrixGenerator
import com.example.data.cloud.recomputeBalancesFromLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncLedgerAndQrTest {

    @Test
    fun ledgerTransactionIds_areDeterministicAndSanitized() {
        val id1 = LedgerTransactionIds.choreApproval("chore/123", "2026-W52")
        val id2 = LedgerTransactionIds.choreApproval("chore/123", "2026-W52")
        assertEquals(id1, id2)
        assertTrue(id1.startsWith("tx_chore_"))
        assertFalse(id1.contains("/"))

        assertEquals(
            LedgerTransactionIds.paydayPayout("child_1", "2026-12-27"),
            "tx_payday_child_1_2026-12-27"
        )
        assertEquals(
            LedgerTransactionIds.allowance("child_1", "2026-W52"),
            "tx_allow_child_1_2026-W52"
        )
        assertEquals(
            LedgerTransactionIds.interest("child_1", "2026-W52"),
            "tx_int_child_1_2026-W52"
        )
    }

    @Test
    fun recomputeBalancesFromLedger_ignoresRefundedAndNeverGoesNegative() {
        val child = ChildProfile(
            id = "kid_1",
            name = "Maya",
            balancePence = 9999L,
            pointsBalance = 500L
        )
        val txs = listOf(
            WalletTransaction(
                id = "tx_1",
                childId = "kid_1",
                title = "Allowance",
                amountPence = 300L,
                pointsDelta = 0L,
                type = TransactionType.WEEKLY_ALLOWANCE.name,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = 1L
            ),
            WalletTransaction(
                id = "tx_2",
                childId = "kid_1",
                title = "Tidy bedroom",
                amountPence = 150L,
                pointsDelta = 10L,
                type = TransactionType.EARN_CHORE.name,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = 2L
            ),
            WalletTransaction(
                id = "tx_3",
                childId = "kid_1",
                title = "Refunded reward",
                amountPence = -200L,
                pointsDelta = -5L,
                type = TransactionType.REDEEM_REWARD.name,
                status = TransactionStatus.REFUNDED.name,
                createdAtEpochMs = 3L
            ),
            WalletTransaction(
                id = "tx_4",
                childId = "kid_1",
                title = "Book shop",
                amountPence = -100L,
                pointsDelta = 0L,
                type = TransactionType.REDEEM_REWARD.name,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = 4L
            ),
            WalletTransaction(
                id = "tx_other",
                childId = "kid_2",
                title = "Sibling chore",
                amountPence = 500L,
                pointsDelta = 25L,
                type = TransactionType.EARN_CHORE.name,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = 5L
            )
        )

        val updated = recomputeBalancesFromLedger(listOf(child), txs)
        assertEquals(350L, updated.first().balancePence)
        assertEquals(10L, updated.first().pointsBalance)
    }

    @Test
    fun qrCodeMatrixGenerator_producesValidVersion2FinderPatterns() {
        val matrix = QrCodeMatrixGenerator.encode("tidypay://join/482910")
        assertEquals(25, matrix.size)
        matrix.forEach { row -> assertEquals(25, row.size) }

        // Top-left, top-right, bottom-left finder corners must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[3][3]) // center dot

        assertTrue(matrix[0][18])
        assertTrue(matrix[0][24])
        assertTrue(matrix[3][21])

        assertTrue(matrix[18][0])
        assertTrue(matrix[24][0])
        assertTrue(matrix[21][3])

        // Separators around top-left finder must be light
        assertFalse(matrix[7][0])
        assertFalse(matrix[0][7])
    }
}
