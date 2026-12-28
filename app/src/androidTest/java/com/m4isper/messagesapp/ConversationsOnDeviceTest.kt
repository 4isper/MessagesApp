package com.m4isper.messagesapp

import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Сквозные сценарии на настоящем устройстве/эмуляторе с реальным Telephony-провайдером
 * и постоянным хранилищем предпочтений:
 * — отмена архивации и удаления (в том числе свайпом) возвращает диалог в список на экране;
 * — новое входящее SMS от незнакомого номера появляется вверху списка.
 *
 * Требуется установленное debug-приложение; роль SMS и разрешения тест выдаёт сам.
 */
@RunWith(AndroidJUnit4::class)
class ConversationsOnDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val seededMessages = mutableListOf<Long>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        seededMessages.forEach { id -> DeviceSmsSupport.deleteMessage(context, id) }
        seededMessages.clear()
    }

    private var addressSeed = 0

    private fun uniqueAddress(): String {
        addressSeed += 1
        val tail = (System.nanoTime() / 1_000L + addressSeed * 131L) % 10_000_000L
        return "+7999" + tail.toString().padStart(7, '0')
    }

    private fun launchWithSeededChat(body: String): Pair<Long, Long> {
        DeviceSmsSupport.ensureRoleAndPermissions()
        val address = uniqueAddress()
        val messageId = DeviceSmsSupport.insertIncomingSms(context, address, body)
        seededMessages += messageId
        val threadId = DeviceSmsSupport.threadIdOf(context, messageId)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitConversation(threadId)
        return threadId to messageId
    }

    private fun awaitConversation(threadId: Long) {
        compose.waitUntil(timeoutMillis = AWAIT_UI_MILLIS) {
            compose.onAllNodesWithTag(conversationTag(threadId)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun conversationTag(threadId: Long): String = "conversation_$threadId"

    private fun clickAnyOf(vararg texts: String) {
        val matcher = texts.map { text -> hasText(text) }.reduce { acc, item -> acc or item }
        compose.onNode(matcher).performClick()
    }

    private fun waitUntilGone(tag: String) {
        compose.waitUntil(timeoutMillis = AWAIT_UI_MILLIS) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitUntilShown(tag: String) {
        compose.waitUntil(timeoutMillis = AWAIT_UI_MILLIS) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun archivedChatReturnsToTheListAfterUndo() {
        val (threadId, _) = launchWithSeededChat("Сообщение для проверки отмены архивации")
        val tag = conversationTag(threadId)

        compose.onNodeWithTag("conversation_menu_$threadId").performClick()
        clickAnyOf("В архив", "Archive")
        waitUntilGone(tag)

        clickAnyOf("Отменить", "Undo")
        waitUntilShown(tag)

        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    @Test
    fun deletedChatReturnsToTheListAfterUndoWithoutProviderDelete() {
        val (threadId, _) = launchWithSeededChat("Сообщение для проверки отмены удаления")
        val tag = conversationTag(threadId)

        compose.onNodeWithTag("conversation_menu_$threadId").performClick()
        clickAnyOf("Удалить диалог", "Delete chat")
        clickAnyOf("Удалить", "Delete")
        waitUntilGone(tag)

        clickAnyOf("Отменить", "Undo")
        waitUntilShown(tag)

        compose.onNodeWithTag(tag).assertIsDisplayed()
        assertTrue(
            "Отмена удаления не должна трогать провайдер",
            DeviceSmsSupport.messageCountInThread(context, threadId) > 0,
        )
    }

    @Test
    fun newIncomingSmsConversationAppearsAtTheTop() {
        DeviceSmsSupport.ensureRoleAndPermissions()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // Экран списка готов и стоит в самом верху ленты.
        compose.waitUntil(timeoutMillis = AWAIT_UI_MILLIS) {
            compose.onAllNodesWithTag("new_message_fab").fetchSemanticsNodes().isNotEmpty()
        }

        val address = uniqueAddress()
        val messageId = DeviceSmsSupport.insertIncomingSms(context, address, "Новое входящее от незнакомого номера")
        seededMessages += messageId
        val threadId = DeviceSmsSupport.threadIdOf(context, messageId)

        awaitConversation(threadId)
        compose.onNodeWithTag(conversationTag(threadId)).assertIsDisplayed()
    }

    private companion object {
        const val AWAIT_UI_MILLIS = 15_000L
    }

    @Test
    fun batchArchivedChatsReturnToTheListAfterUndo() {
        DeviceSmsSupport.ensureRoleAndPermissions()
        val now = System.currentTimeMillis()
        val firstMessage =
            DeviceSmsSupport.insertIncomingSms(
                context,
                uniqueAddress(),
                "Первое для пакетного архива",
                now,
            )
        seededMessages += firstMessage
        val secondMessage =
            DeviceSmsSupport.insertIncomingSms(context, uniqueAddress(), "Второе для пакетного архива", now + 1)
        seededMessages += secondMessage
        val firstThread = DeviceSmsSupport.threadIdOf(context, firstMessage)
        val secondThread = DeviceSmsSupport.threadIdOf(context, secondMessage)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitConversation(firstThread)
        awaitConversation(secondThread)

        compose.onNodeWithTag("more_actions_button").performClick()
        compose.onNodeWithTag("select_chats_menu_item").performClick()
        compose.onNodeWithTag(conversationTag(firstThread)).performClick()
        compose.onNodeWithTag(conversationTag(secondThread)).performClick()
        compose.onNodeWithTag("selection_archive").performClick()
        waitUntilGone(conversationTag(firstThread))
        waitUntilGone(conversationTag(secondThread))

        clickAnyOf("Отменить", "Undo")
        waitUntilShown(conversationTag(firstThread))
        waitUntilShown(conversationTag(secondThread))

        compose.onNodeWithTag(conversationTag(firstThread)).assertIsDisplayed()
        compose.onNodeWithTag(conversationTag(secondThread)).assertIsDisplayed()
    }

    @Test
    fun swipedToDeleteChatReturnsAfterUndoAndIsNotDismissedAgain() {
        val (threadId, _) = launchWithSeededChat("Сообщение для проверки отмены свайпа-удаления")
        val tag = conversationTag(threadId)

        compose.onNodeWithTag(tag).performTouchInput { swipeLeft() }
        waitUntilGone(tag)

        clickAnyOf("Отменить", "Undo")
        waitUntilShown(tag)
        // Строка не должна повторно «смахнуться» из восстановленного dismissed-состояния.
        SystemClock.sleep(700)
        compose.waitForIdle()

        compose.onNodeWithTag(tag).assertIsDisplayed()
        assertTrue(
            "Отмена свайп-удаления не должна трогать провайдер",
            DeviceSmsSupport.messageCountInThread(context, threadId) > 0,
        )
    }

    @Test
    fun swipedToArchiveChatReturnsAfterUndoAndIsNotArchivedAgain() {
        val (threadId, _) = launchWithSeededChat("Сообщение для проверки отмены свайпа-архивации")
        val tag = conversationTag(threadId)

        compose.onNodeWithTag(tag).performTouchInput { swipeRight() }
        waitUntilGone(tag)

        clickAnyOf("Отменить", "Undo")
        waitUntilShown(tag)
        SystemClock.sleep(700)
        compose.waitForIdle()

        compose.onNodeWithTag(tag).assertIsDisplayed()
    }
}
