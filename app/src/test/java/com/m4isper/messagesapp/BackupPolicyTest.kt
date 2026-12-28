package com.m4isper.messagesapp

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.res.XmlResourceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * Политика бэкапа: приложение обещает, что данные сообщений и замка не покидают
 * устройство. Поэтому allowBackup выключен, а правила явно исключают все домены
 * из облачного бэкапа и переноса на новое устройство (на Android 12+ одного
 * allowBackup="false" для device-to-device недостаточно).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupPolicyTest {
    private val application: Application = RuntimeEnvironment.getApplication() as Application

    @Test
    fun allowBackupIsDisabledInManifest() {
        val flags = application.applicationInfo.flags
        assertFalse(
            "FLAG_ALLOW_BACKUP must be off: private prefs hold drafts, templates, scheduled SMS and the PIN verifier",
            flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
        )
    }

    @Test
    fun cloudBackupExcludesEveryDomain() {
        assertEquals(ALL_EXCLUDES, excludesBySection(R.xml.data_extraction_rules, "cloud-backup"))
    }

    @Test
    fun deviceTransferExcludesEveryDomain() {
        assertEquals(ALL_EXCLUDES, excludesBySection(R.xml.data_extraction_rules, "device-transfer"))
    }

    @Test
    fun legacyFullBackupExcludesEveryDomain() {
        assertEquals(ALL_EXCLUDES, excludesBySection(R.xml.backup_rules, section = null))
    }

    private fun excludesBySection(
        xmlRes: Int,
        section: String?,
    ): Set<Pair<String, String>> {
        val parser: XmlResourceParser = application.resources.getXml(xmlRes)
        val excludes = mutableSetOf<Pair<String, String>>()
        var current: String? = null
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name
                if (event == XmlPullParser.START_TAG && tag in SECTIONS) {
                    current = tag
                } else if (event == XmlPullParser.END_TAG && tag == current) {
                    current = null
                } else if (isExcludeTag(event, tag) && matchesSection(section, current)) {
                    excludes += excludeOf(parser)
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        return excludes
    }

    private fun isExcludeTag(
        event: Int,
        tag: String?,
    ): Boolean = event == XmlPullParser.START_TAG && tag == "exclude"

    private fun matchesSection(
        section: String?,
        current: String?,
    ): Boolean = section == null || current == section

    private fun excludeOf(parser: XmlResourceParser): Pair<String, String> {
        val domain = parser.getAttributeValue(null, "domain").orEmpty()
        val path = parser.getAttributeValue(null, "path").orEmpty()
        return domain to path
    }

    private companion object {
        val SECTIONS = setOf("cloud-backup", "device-transfer")

        val DOMAINS =
            listOf(
                "root",
                "file",
                "database",
                "sharedpref",
                "external",
                "device_root",
                "device_file",
                "device_database",
                "device_sharedpref",
            )

        val ALL_EXCLUDES: Set<Pair<String, String>> = DOMAINS.map { it to "." }.toSet()
    }
}
