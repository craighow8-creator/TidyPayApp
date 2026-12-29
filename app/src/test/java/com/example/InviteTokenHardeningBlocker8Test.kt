package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.cloud.CloudInvite
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.InviteDocumentSnapshotData
import com.example.data.cloud.InviteTokenPolicy
import com.example.data.cloud.InviteValidationOutcome
import com.example.data.cloud.QrCodeMatrixGenerator
import com.example.data.cloud.validateInviteDocumentForRedemption
import com.example.ui.screens.LinkChildDeviceDialog
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.ln

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InviteTokenHardeningBlocker8Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun inviteTokenPolicy_generatesHighEntropyUnambiguousTokensAndLinks() {
        val generated = (1..200).map { InviteTokenPolicy.generateToken() }
        assertEquals("CSPRNG tokens must not collide across 200 draws", 200, generated.distinct().size)

        generated.forEach { token ->
            assertEquals(InviteTokenPolicy.TOKEN_LENGTH, token.length)
            assertTrue(token.all { it in InviteTokenPolicy.TOKEN_ALPHABET })
            assertTrue(InviteTokenPolicy.isHighEntropyToken(token))
            assertFalse(InviteTokenPolicy.isLegacySixDigitCode(token))
            assertTrue(InviteTokenPolicy.isAcceptableRedeemToken(token))
        }

        // Verify cryptographic keyspace exceeds 128 bits: 24 * log2(58) ~= 140.6 bits
        val entropyBits = InviteTokenPolicy.TOKEN_LENGTH * (ln(InviteTokenPolicy.TOKEN_ALPHABET.length.toDouble()) / ln(2.0))
        assertTrue("Expected >= 128 bits of entropy, got $entropyBits", entropyBits >= 128.0)

        val token = generated.first()
        val invite = CloudInvite(
            code = token,
            householdId = "hh_1",
            householdName = "Taylors",
            role = "child",
            linkedChildId = "child_maya",
            linkedChildName = "Maya",
            expiresAtEpochMs = System.currentTimeMillis() + InviteTokenPolicy.INVITE_TTL_MS
        )
        assertTrue(invite.isHighEntropyToken)
        assertEquals("tidypay://join/$token", invite.qrPayload)
        assertEquals("tidypay://join/$token", invite.shareLink)
        val shareText = InviteTokenPolicy.buildShareMessage(invite)
        assertTrue(shareText.contains("tidypay://join/$token"))
        assertTrue(shareText.contains(token))
    }

    @Test
    fun inviteNormalization_andQrGenerator_supportHighEntropyUrlsWithoutTruncation() {
        val token = InviteTokenPolicy.generateToken()
        assertEquals(token, InviteTokenPolicy.normalizeInviteInput("  tidypay://join/$token?utm_source=share#top  "))
        assertEquals(token, InviteTokenPolicy.normalizeInviteInput(token.chunked(4).joinToString(" ")))
        assertEquals("482910", InviteTokenPolicy.normalizeInviteInput("tidypay://join/482910"))

        assertFalse(InviteTokenPolicy.isAcceptableRedeemToken("12345"))
        assertFalse(InviteTokenPolicy.isAcceptableRedeemToken("short_tok"))
        assertFalse(InviteTokenPolicy.isHighEntropyToken("123456789012345678901234"))

        // High-entropy token URL (39 bytes) expands cleanly to Version 3-L (29x29)
        val v3Matrix = QrCodeMatrixGenerator.encode("tidypay://join/$token")
        assertEquals(29, v3Matrix.size)
        assertTrue(v3Matrix[0][0])
        assertTrue(v3Matrix[3][25]) // top-right finder center
        assertTrue(v3Matrix[25][3]) // bottom-left finder center

        // Longer token URL (60 bytes) expands cleanly to Version 4-L (33x33)
        val v4Matrix = QrCodeMatrixGenerator.encode("tidypay://join/" + "A".repeat(45))
        assertEquals(33, v4Matrix.size)
        assertTrue(v4Matrix[3][29])
    }

    @Test
    fun validateInviteDocumentForRedemption_enforcesStrictExpiryBounds() {
        val now = 1_700_000_000_000L
        val token = InviteTokenPolicy.generateToken()
        val valid = InviteDocumentSnapshotData(
            exists = true,
            token = token,
            householdId = "hh_1",
            householdName = "Taylors",
            role = "parent",
            redeemed = false,
            createdAtEpochMs = now - 60_000L,
            expiresAtEpochMs = now + 14L * 60_000L
        )
        assertTrue(validateInviteDocumentForRedemption(valid, now) is InviteValidationOutcome.Valid)

        // Exact expiry boundary & past expiry are rejected
        assertTrue(validateInviteDocumentForRedemption(valid.copy(expiresAtEpochMs = now), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(valid.copy(expiresAtEpochMs = now - 1L), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(valid.copy(expiresAtEpochMs = null), now) is InviteValidationOutcome.Invalid)

        // Forged future expiry beyond 16-minute bound is rejected
        assertTrue(
            validateInviteDocumentForRedemption(
                valid.copy(expiresAtEpochMs = now + InviteTokenPolicy.MAX_ALLOWED_INVITE_TTL_MS + 1_000L),
                now
            ) is InviteValidationOutcome.Invalid
        )

        // Lifetime from creation > 16 minutes is rejected even if remaining < 16m
        assertTrue(
            validateInviteDocumentForRedemption(
                valid.copy(
                    createdAtEpochMs = now - 10L * 60_000L,
                    expiresAtEpochMs = now + 10L * 60_000L
                ),
                now
            ) is InviteValidationOutcome.Invalid
        )

        assertTrue(InviteTokenPolicy.validateCreationExpiryBounds(now, now + InviteTokenPolicy.INVITE_TTL_MS))
        assertFalse(InviteTokenPolicy.validateCreationExpiryBounds(now, now))
        assertFalse(InviteTokenPolicy.validateCreationExpiryBounds(now, now + InviteTokenPolicy.MAX_ALLOWED_INVITE_TTL_MS + 1L))
    }

    @Test
    fun validateInviteDocumentForRedemption_rejectsReplayedMissingAndMalformedInvites_andAllowsValidLegacy() {
        val now = 1_700_000_000_000L
        val token = InviteTokenPolicy.generateToken()
        val base = InviteDocumentSnapshotData(
            exists = true,
            token = token,
            householdId = "hh_1",
            role = "child",
            linkedChildId = "child_1",
            redeemed = false,
            createdAtEpochMs = now - 30_000L,
            expiresAtEpochMs = now + 10L * 60_000L
        )

        // Replay flags
        assertTrue(validateInviteDocumentForRedemption(base.copy(redeemed = true), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(redeemedByUid = "uid_other"), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(redeemedAtEpochMs = now - 5_000L), now) is InviteValidationOutcome.Invalid)

        // Missing or invalid tokens / claims
        assertTrue(validateInviteDocumentForRedemption(base.copy(exists = false), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(token = "bad"), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(householdId = ""), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(role = "admin"), now) is InviteValidationOutcome.Invalid)
        assertTrue(validateInviteDocumentForRedemption(base.copy(linkedChildId = ""), now) is InviteValidationOutcome.Invalid)

        // Pre-existing unexpired 6-digit invite remains redeemable during transition window
        val legacyUnexpired = base.copy(token = "482910")
        assertTrue(validateInviteDocumentForRedemption(legacyUnexpired, now) is InviteValidationOutcome.Valid)
    }

    @Test
    fun linkChildDeviceDialog_acceptsAndPreservesFullHighEntropyShareToken() {
        val token = InviteTokenPolicy.generateToken()
        var submittedToken: String? = null

        composeTestRule.setContent {
            TidyPayTheme {
                LinkChildDeviceDialog(
                    cloudSession = CloudSessionState(isSignedIn = true),
                    initialCode = "",
                    onGoogleSignInSuccess = {},
                    onGoogleSignInError = {},
                    onJoinWithCode = { submittedToken = it },
                    onOpenOfflineNearbySync = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("child_link_code_input").performTextInput("tidypay://join/$token")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(token, submittedToken)
    }
}
