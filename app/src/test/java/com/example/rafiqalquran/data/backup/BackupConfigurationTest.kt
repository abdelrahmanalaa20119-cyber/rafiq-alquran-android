package com.example.rafiqalquran.data.backup

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Guards the privacy contract expressed in the manifest and backup rule resources. */
@RunWith(RobolectricTestRunner::class)
class BackupConfigurationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun automaticBackupIsDisabled() {
        val flags = context.applicationInfo.flags

        assertEquals(0, flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun backupRuleResourcesResolveToXmlFiles() {
        // The manifest references both resources; aapt2 rejects unknown attributes at build time,
        // so resolving them here confirms the declared rules exist and parse.
        assertNotNull(context.resources.getXml(R.xml.data_extraction_rules))
        assertNotNull(context.resources.getXml(R.xml.backup_rules))
    }

    @Test
    fun appRequestsOnlyCoarseLocationAndTheAndroidxInjectedReceiverPermission() {
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = packageInfo.requestedPermissions?.toList().orEmpty()

        // The only location permission is coarse, requested from the explicit Home action.
        // androidx.core also adds this signature-level permission for registerReceiver on Android 13+.
        assertEquals(
            setOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            ),
            permissions.toSet(),
        )
        assertEquals(2, permissions.size)
        assertFalse(permissions.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertFalse(permissions.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
        assertFalse(permissions.contains(Manifest.permission.INTERNET))
        assertFalse(permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(permissions.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertFalse(permissions.contains(Manifest.permission.RECEIVE_BOOT_COMPLETED))
        assertFalse(permissions.contains(Manifest.permission.SCHEDULE_EXACT_ALARM))
        assertFalse(permissions.contains(Manifest.permission.READ_EXTERNAL_STORAGE))
        assertFalse(permissions.contains(Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }

    @Test
    fun dataExtractionRulesExcludeEveryDomainFromCloudBackupAndDeviceTransfer() {
        val counts = countExcludes(R.xml.data_extraction_rules)

        assertEquals(9, counts["cloud-backup"])
        assertEquals(9, counts["device-transfer"])
    }

    @Test
    fun crossPlatformTransferIsNotConfigured() {
        // The section requires a real iOS bundleId/teamId/contentVersion; with no iOS companion app
        // there is nothing legitimate to put there, so it must stay absent rather than incomplete.
        val elements = elementNames(R.xml.data_extraction_rules)

        assertFalse(
            "cross-platform-transfer must not be declared without verified iOS identifiers",
            elements.contains("cross-platform-transfer"),
        )
        assertFalse(elements.contains("platform-specific-params"))
    }

    @Test
    fun dataExtractionRulesParseAsACompleteDocument() {
        val parser = context.resources.getXml(R.xml.data_extraction_rules)
        var rootElement: String? = null
        var sections = 0
        parser.use { xml ->
            while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                if (xml.eventType == XmlResourceParser.START_TAG) {
                    when {
                        rootElement == null -> rootElement = xml.name
                        xml.name == "cloud-backup" || xml.name == "device-transfer" -> sections += 1
                    }
                }
            }
        }

        assertEquals("data-extraction-rules", rootElement)
        assertEquals(2, sections)
    }

    @Test
    fun legacyBackupRulesExcludeEveryDomain() {
        val counts = countExcludes(R.xml.backup_rules)

        assertEquals(9, counts["full-backup-content"])
    }

    private fun elementNames(resourceId: Int): Set<String> {
        val names = mutableSetOf<String>()
        val parser: XmlResourceParser = context.resources.getXml(resourceId)
        parser.use { xml ->
            while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                if (xml.eventType == XmlResourceParser.START_TAG) names += xml.name
            }
        }
        return names
    }

    private fun countExcludes(resourceId: Int): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        var section = "none"
        val parser: XmlResourceParser = context.resources.getXml(resourceId)
        parser.use { xml ->
            while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                if (xml.eventType != XmlResourceParser.START_TAG) continue
                when (xml.name) {
                    "cloud-backup", "device-transfer", "full-backup-content" -> section = xml.name
                    "exclude" -> counts[section] = (counts[section] ?: 0) + 1
                }
            }
        }
        return counts
    }
}
