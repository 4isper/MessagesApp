package com.m4isper.messagesapp.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Генератор baseline-профиля: холодный старт (список диалогов) и прокрутка чата.
 *
 * Чтобы ленте чата было что прокручивать, перед запуском засевается длинный диалог
 * входящими через эмуляторную консоль (обычные SMS, реальный путь приёма):
 *
 *   adb shell cmd role add-role-holder android.app.role.SMS com.m4isper.messagesapp
 *   for p in READ_SMS SEND_SMS RECEIVE_SMS RECEIVE_MMS READ_CONTACTS READ_PHONE_STATE POST_NOTIFICATIONS; do
 *     adb shell pm grant com.m4isper.messagesapp android.permission.$p
 *   done
 *   for i in $(seq 1 60); do adb emu sms send +79990000042 "Baseline profile message #$i"; done
 *   ./gradlew :app:generateReleaseBaselineProfile
 *
 * Генератор сам выдаёт приложению роль SMS по умолчанию и разрешения (на случай
 * чистой установки), открывает диалог с [SEEDED_ADDRESS] и прокручивает ленту.
 * Профиль копируется в app/src/release/generated/baselineProfiles/.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Холодный старт: только он попадает в startup-профиль (классы primary dex). */
    @Test
    fun coldStart() {
        prepareApp()
        rule.collect(
            packageName = APP_PACKAGE,
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
        }
    }

    /** Открытие диалога и прокрутка ленты: baseline-профиль без startup-части. */
    @Test
    fun chatScroll() {
        prepareApp()
        rule.collect(
            packageName = APP_PACKAGE,
            includeInStartupProfile = false,
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
            val conversation = device.wait(Until.findObject(By.textContains(SEEDED_ADDRESS)), TIMEOUT_MS)
            if (conversation != null) {
                conversation.click()
                device.waitForIdle()
                scrollChat()
            }
        }
    }

    private fun MacrobenchmarkScope.scrollChat() {
        val timeline = device.wait(Until.findObject(By.scrollable(true)), TIMEOUT_MS) ?: return
        repeat(SCROLLS) {
            timeline.fling(Direction.DOWN)
            device.waitForIdle()
        }
        repeat(SCROLLS) {
            timeline.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    /** Роль SMS по умолчанию и разрешения: без них приложение не покажет переписку. */
    private fun prepareApp() {
        val shell = InstrumentationRegistry.getInstrumentation().uiAutomation
        shell.executeShellCommand("cmd role add-role-holder android.app.role.SMS $APP_PACKAGE").close()
        PERMISSIONS.forEach { permission ->
            shell.executeShellCommand("pm grant $APP_PACKAGE android.permission.$permission").close()
        }
    }

    private companion object {
        const val APP_PACKAGE = "com.m4isper.messagesapp"
        const val SEEDED_ADDRESS = "+79990000042"
        const val TIMEOUT_MS = 5_000L
        const val SCROLLS = 4
        val PERMISSIONS =
            listOf(
                "READ_SMS",
                "SEND_SMS",
                "RECEIVE_SMS",
                "RECEIVE_MMS",
                "READ_CONTACTS",
                "READ_PHONE_STATE",
                "POST_NOTIFICATIONS",
            )
    }
}
