package com.m4isper.messagesapp.presentation.settings

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.m4isper.messagesapp.BuildConfig
import com.m4isper.messagesapp.R
import com.m4isper.messagesapp.presentation.common.links.openEmail
import com.m4isper.messagesapp.presentation.common.links.openWebsite
import com.m4isper.messagesapp.presentation.settings.components.SettingsActionRow
import com.m4isper.messagesapp.presentation.settings.components.SettingsInfo
import com.m4isper.messagesapp.presentation.settings.components.SettingsNote

/** Адрес разработчика: одна точка правды для строки «написать». */
private const val DEVELOPER_EMAIL = "m4isper@gmail.com"

/** Официальный сайт разработчика. */
private const val DEVELOPER_WEBSITE_URL = "https://4isper.com"

/** Хост без схемы — подпись строки: сразу видно, куда ведёт ссылка. */
private const val DEVELOPER_WEBSITE_LABEL = "4isper.com"

/** Заглушка политики конфиденциальности: заменить на боевой адрес, когда он появится. */
private const val PRIVACY_URL = "https://4isper.github.io/messagesapp-privacy/"

/** Хост в подписи строки: видно, что откроется браузер, а не экран приложения. */
private const val PRIVACY_HOST = "4isper.github.io"

/** Исходники: лицензия даёт на них право, так что ссылка должна быть под рукой. */
private const val REPOSITORY_URL = "https://github.com/4isper/MessagesApp"

/** Хост и путь без схемы — подпись строки, она читается как адрес. */
private const val REPOSITORY_LABEL = "github.com/4isper/MessagesApp"

/** Лицензия самого приложения: название не переводят, оно юридическое. */
internal const val APP_LICENSE = "Apache License 2.0"

/** Правообладатель: та же строка, что в NOTICE в корне репозитория. */
internal const val COPYRIGHT = "© 2026 4isper"

/** «О программе»: версия, сайт и связь с разработчиком, политика, лицензии, поддержка. */
@Composable
internal fun aboutRows(
    context: Context,
    handlers: SettingsMainHandlers,
): List<SettingsRowSpec> =
    listOf(
        SettingsRowSpec(
            key = "version",
            title = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            testTag = "app_version",
            searchable = false,
        ) {
            SettingsInfo(
                label = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                testTag = "app_version",
            )
        },
        SettingsRowSpec(
            key = "developer_website",
            title = stringResource(R.string.settings_developer_website),
            subtitle = DEVELOPER_WEBSITE_LABEL,
            testTag = "settings_developer_website",
            keywords = "developer website site author 4isper",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Public,
                title = stringResource(R.string.settings_developer_website),
                subtitle = DEVELOPER_WEBSITE_LABEL,
                onClick = { openWebsite(context, DEVELOPER_WEBSITE_URL) },
                testTag = "settings_developer_website",
                trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
            )
        },
        SettingsRowSpec(
            key = "contact_developer",
            title = stringResource(R.string.settings_contact_developer),
            subtitle = DEVELOPER_EMAIL,
            testTag = "settings_contact_developer",
            keywords = "contact developer email mail write feedback",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.MailOutline,
                title = stringResource(R.string.settings_contact_developer),
                subtitle = DEVELOPER_EMAIL,
                onClick = { openEmail(context, DEVELOPER_EMAIL) },
                testTag = "settings_contact_developer",
                trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
            )
        },
        SettingsRowSpec(
            key = "privacy_policy",
            title = stringResource(R.string.settings_privacy_policy),
            subtitle = PRIVACY_HOST,
            testTag = "settings_privacy_policy",
            keywords = "privacy policy personal data",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.PrivacyTip,
                title = stringResource(R.string.settings_privacy_policy),
                subtitle = PRIVACY_HOST,
                onClick = { openWebsite(context, PRIVACY_URL) },
                testTag = "settings_privacy_policy",
                trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
            )
        },
        SettingsRowSpec(
            key = "privacy_note",
            title = stringResource(R.string.settings_about_privacy),
            testTag = "app_privacy_note",
            searchable = false,
        ) {
            SettingsNote(
                text = stringResource(R.string.settings_about_privacy),
                modifier = Modifier.testTag("app_privacy_note"),
            )
        },
        SettingsRowSpec(
            key = "licenses",
            title = stringResource(R.string.settings_licenses_title),
            subtitle = stringResource(R.string.settings_licenses_summary),
            testTag = "settings_licenses",
            keywords = "licenses open source apache notice copyright",
        ) {
            SettingsActionRow(
                icon = Icons.AutoMirrored.Filled.Article,
                title = stringResource(R.string.settings_licenses_title),
                subtitle = stringResource(R.string.settings_licenses_summary),
                onClick = { handlers.onOpenSubScreen(SettingsSubScreen.LICENSES) },
                testTag = "settings_licenses",
            )
        },
        SettingsRowSpec(
            key = "source_code",
            title = stringResource(R.string.settings_source_code),
            subtitle = REPOSITORY_LABEL,
            testTag = "settings_source_code",
            keywords = "source code github repository open source",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.Code,
                title = stringResource(R.string.settings_source_code),
                subtitle = REPOSITORY_LABEL,
                onClick = { openWebsite(context, REPOSITORY_URL) },
                testTag = "settings_source_code",
                trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
            )
        },
        SettingsRowSpec(
            key = "support_developer",
            title = stringResource(R.string.settings_support_developer),
            testTag = "settings_support_developer",
            keywords = "support developer donate donation boosty donationalerts",
        ) {
            SettingsActionRow(
                icon = Icons.Filled.FavoriteBorder,
                title = stringResource(R.string.settings_support_developer),
                onClick = handlers.onSupportClick,
                testTag = "settings_support_developer",
            )
        },
        SettingsRowSpec(
            key = "copyright",
            title = "$COPYRIGHT · $APP_LICENSE",
            testTag = "app_copyright",
            searchable = false,
        ) {
            SettingsNote(
                text = "$COPYRIGHT · $APP_LICENSE",
                modifier = Modifier.testTag("app_copyright"),
            )
        },
    )
