package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Google Play policy, metadata hygiene, and manifest security checks.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseReadinessTest {

    @Test
    fun appTitleMeetsGooglePlayMetadataPolicy() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TidyPay", appName)
        assertTrue("App title must be <= 30 chars, got ${appName.length}", appName.length <= 30)
        assertFalse("App title must not be ALL CAPS", appName == appName.uppercase())
        val lower = appName.lowercase()
        listOf("free", "best", "#1", "top").forEach { buzz ->
            assertFalse("App title must not contain promotional word '$buzz'", lower.contains(buzz))
        }
    }

    @Test
    fun requiredPlayAndAccessibilityStringsArePopulated() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requiredIds = listOf(
            R.string.app_name,
            R.string.privacy_policy_title,
            R.string.privacy_policy_effective_date,
            R.string.privacy_policy_contact_footer,
            R.string.widget_kid_label,
            R.string.widget_parent_label,
            R.string.appearance_card_title,
            R.string.appearance_card_subtitle,
            R.string.appearance_mode_system,
            R.string.appearance_mode_light,
            R.string.appearance_mode_dark
        )
        requiredIds.forEach { resId ->
            val value = context.getString(resId)
            assertTrue("String resource $resId must not be blank", value.isNotBlank())
        }
    }

    @Test
    fun manifestDeclaresNoBroadStorageOrMediaPermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val forbidden = setOf(
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.SCHEDULE_EXACT_ALARM",
            "android.permission.USE_EXACT_ALARM",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.QUERY_ALL_PACKAGES",
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_ADSERVICES_AD_ID",
            "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
            "android.permission.ACCESS_ADSERVICES_TOPICS"
        )
        val violations = requested.intersect(forbidden)
        assertTrue("Forbidden Play or Families Policy permissions declared: $violations", violations.isEmpty())
    }

    @Test
    fun manifestReceiversAndProvidersAreNotExported() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
        )
        val appReceivers = pkgInfo.receivers
            ?.filter { it.name.startsWith("com.example.") }
            .orEmpty()
        assertTrue("Expected at least one app receiver", appReceivers.isNotEmpty())
        appReceivers.forEach { receiver ->
            assertFalse(
                "Receiver ${receiver.name} must not be exported",
                receiver.exported
            )
        }
        val appProviders = pkgInfo.providers
            ?.filter {
                it.name.startsWith("com.example.") ||
                    it.name == "androidx.core.content.FileProvider"
            }
            .orEmpty()
        assertTrue("Expected at least one app provider", appProviders.isNotEmpty())
        appProviders.forEach { provider ->
            assertFalse(
                "Provider ${provider.name} must not be exported",
                provider.exported
            )
        }
    }
}
