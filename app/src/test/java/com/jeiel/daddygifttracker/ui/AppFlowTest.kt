package com.jeiel.daddygifttracker.ui

import android.app.KeyguardManager
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddygifttracker.LedgerApp
import com.jeiel.daddygifttracker.MainActivity
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.domain.Days
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 진짜 앱을 띄워 사람이 하는 순서대로 누르고, 저장된 장부로 확인한다. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w392dp-h820dp-port-notnight-420dpi")
class AppFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app: LedgerApp = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<out ComponentActivity>? = null

    private fun ledger(): Ledger = runBlocking { app.repository.snapshot() }
    private fun waitFor(text: String) = rule.waitUntil(10_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitUntil(check: (Ledger) -> Boolean) = rule.waitUntil(10_000) { check(ledger()) }
    private fun tap(text: String) = rule.onAllNodesWithText(text).onFirst().performClick()

    @Before fun empty() = runBlocking { app.repository.replaceAll(Ledger()) }
    @After fun close() { scenario?.close() }

    private fun open(intent: Intent = Intent(app, MainActivity::class.java)) { scenario = ActivityScenario.launch<MainActivity>(intent) }

    @Test
    fun firstRecordThenDeleteAndUndo() {
        open()
        waitFor("첫 기록 남기기")
        tap("첫 기록 남기기")
        waitFor("누구에게 보냈나요")
        // 빈 채로 저장하면 저장하지 않고 무엇이 빠졌는지 알려 준다.
        tap("저장")
        waitFor("이름을 적어 주세요")
        assertTrue(ledger().isEmpty)

        rule.onNode(hasSetTextAction() and hasText("누구에게 보냈나요")).performTextInput("김민수")
        waitFor("처음 적는 분이에요")
        tap("회사")
        rule.onNodeWithText("10만").performScrollTo().performClick()
        tap("저장")
        waitUntil { it.records.size == 1 }
        val saved = ledger()
        assertEquals("김민수" to "회사", saved.people.single().run { name to relationType })
        assertEquals(listOf(Direction.GIVEN, "결혼", 100_000L, Days.today()), saved.records.single().run { listOf(direction, kind, amount, date) })

        waitFor("보낸 돈")
        rule.onNodeWithContentDescription("기록하기").assertHasClickAction()
        tap("김민수")
        waitFor("기록 고치기")
        rule.onNodeWithContentDescription("기록 지우기").performClick()
        waitUntil { it.records.isEmpty() }
        waitFor("되돌리기")
        tap("되돌리기")
        waitUntil { it.records.size == 1 }
        assertEquals(saved, ledger())
    }

    @Test
    fun sharedInvitationBecomesASchedule() {
        open(
            Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "신랑 김민수\n신부 이서연\n2099년 3월 14일 오후 1시 30분\n장소: 더채플 웨딩홀"),
        )
        waitFor("더채플 웨딩홀")
        tap("저장")
        waitUntil { it.schedules.size == 1 }
        assertEquals(
            listOf("신랑 김민수 · 신부 이서연", "결혼", "2099-03-14", "13:30", "더채플 웨딩홀"),
            ledger().schedules.single().run { listOf(title, kind, date, time, place) },
        )
    }

    @Test
    fun envelopesAreEnteredOneAfterAnother() {
        open()
        waitFor("첫 기록 남기기")
        tap("내 행사")
        waitFor("내 행사 만들기")
        tap("내 행사 만들기")
        waitFor("행사 이름")
        rule.onNode(hasSetTextAction() and hasText("행사 이름")).performTextInput("큰아이 결혼식")
        tap("저장")
        waitFor("봉투에 적힌 이름")
        listOf("이영희" to "5만", "박철수" to "10만").forEachIndexed { index, (name, amount) ->
            rule.onNode(hasSetTextAction() and hasText("봉투에 적힌 이름")).performTextInput(name)
            if (index == 0) tap("친구")
            tap(amount)
            tap("저장하고 다음 봉투")
            waitUntil { it.records.size == index + 1 }
            rule.waitUntil(10_000) { rule.onAllNodesWithText("15만원").fetchSemanticsNodes().isNotEmpty() || index == 0 }
            rule.waitForIdle()
        }
        val ledger = ledger()
        assertTrue(ledger.records.all { it.hostEventId == ledger.hostEvents.single().id && it.direction == Direction.RECEIVED })
        // 앞에서 고른 관계가 다음 봉투로 이어진다.
        assertEquals(listOf("친구", "친구"), ledger.people.map { it.relationType })
    }

    @Test
    fun lockHidesTheLedgerAndKeepsWhatWasBeingTyped() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        app.settings.update { it.copy(appLock = true) }
        try {
            open()
            waitFor("잠금 풀기")
            assertTrue(rule.onAllNodesWithText("첫 기록 남기기").fetchSemanticsNodes().isEmpty())
            app.settings.update { it.copy(appLock = false) }
            waitFor("첫 기록 남기기")
            tap("첫 기록 남기기")
            waitFor("누구에게 보냈나요")
            rule.onNode(hasSetTextAction() and hasText("누구에게 보냈나요")).performTextInput("김민수")
            app.settings.update { it.copy(appLock = true) }
            waitFor("잠금 풀기")
            app.settings.update { it.copy(appLock = false) }
            waitFor("김민수")
        } finally {
            app.settings.update { it.copy(appLock = false) }
        }
    }
}
