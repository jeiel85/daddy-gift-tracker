package com.jeiel.daddygifttracker.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.HostEvent
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.TableImport
import com.jeiel.daddygifttracker.ui.screens.*
import com.jeiel.daddygifttracker.ui.theme.GyeongjosaTheme
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.ImportState
import com.jeiel.daddygifttracker.viewmodel.LedgerActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy

/** 모든 화면을 app/build/screens에 그린다. 그리다 멈추면 시험이 깨지고, 모양은 그림으로 본다. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ScreensTest(private val shot: Shot) {
    @get:Rule val rule = createComposeRule()

    class Shot(val name: String, val device: String = PHONE, val dark: Boolean = false, val font: Float = 1f, val tab: Tab? = null, val content: @Composable () -> Unit) {
        override fun toString() = name
    }

    @Test
    fun draw() {
        RuntimeEnvironment.setQualifiers(shot.device)
        RuntimeEnvironment.setFontScale(shot.font)
        rule.setContent {
            GyeongjosaTheme(shot.dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
                    Column(Modifier.fillMaxSize().background(LocalInk.current.paper)) {
                        Box(Modifier.weight(1f)) {
                            shot.content()
                            if (shot.tab == Tab.LEDGER && shot.name != "05-first-run" || shot.tab == Tab.PEOPLE) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { AddButton(go) }
                        }
                        shot.tab?.let { Tabs(it) {} }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/screens/${shot.name}.png")
    }

    companion object {
        private const val PHONE = "ko-rKR-w392dp-h780dp-port-notnight-420dpi"
        private const val SMALL = "ko-rKR-w340dp-h680dp-port-notnight-320dpi"
        private const val TABLET = "ko-rKR-w900dp-h1280dp-port-notnight-240dpi"
        private const val TODAY = "2026-12-31"

        private val go = Navigator(null)
        private val actions = Proxy.newProxyInstance(LedgerActions::class.java.classLoader, arrayOf(LedgerActions::class.java)) { _, _, _ -> null } as LedgerActions

        private val people = listOf(
            Person(1, "김민수", "회사", "영업2팀", "010-1234-5678", "입사 동기. 큰딸 서연, 작은아들 하준", 5, "1978-01-09"),
            Person(2, "이영희", "친구", "고등학교 동창"), Person(3, "박철수", "회사", "총무팀"),
            Person(4, "최은정", "친척", "외가"), Person(5, "정하늘", "교회"), Person(6, "한지훈", "동창", "대학"),
            Person(7, "오세진", "거래처", "대성산업"), Person(8, "윤미래", "회사", "영업2팀"),
        )

        private fun r(id: Int, p: Int, d: Direction, kind: String, man: Long, date: String, place: String = "", gift: String = "", host: Int? = null, thanked: Boolean = false) =
            LedgerRecord(id, p, d, kind, man * 10_000, gift, date, place, "", host, thanked)

        private val g = Direction.GIVEN
        private val v = Direction.RECEIVED
        private val book = Book(
            Ledger(
                people,
                listOf(
                    r(1, 3, g, "장례", 10, "2026-12-22", "서울병원 장례식장"), r(2, 2, g, "결혼", 10, "2026-12-12", "더채플 웨딩홀"),
                    r(3, 7, g, "개업·이사", 0, "2026-12-03", "", "축하 난"), r(4, 8, g, "돌잔치", 5, "2026-11-21", "파티오 뷔페"),
                    r(5, 1, v, "결혼", 10, "2026-05-16", "라온컨벤션", host = 1, thanked = true), r(6, 4, v, "결혼", 30, "2026-05-16", "라온컨벤션", host = 1),
                    r(7, 6, v, "결혼", 5, "2026-05-16", "라온컨벤션", host = 1), r(8, 5, v, "결혼", 10, "2026-05-16", "라온컨벤션", host = 1, thanked = true),
                    r(9, 1, g, "장례", 5, "2023-08-02", "부산"), r(10, 6, g, "결혼", 10, "2021-10-09"), r(11, 4, g, "명절", 20, "2026-09-25"),
                ).sortedByDescending { it.date },
                listOf(HostEvent(1, "큰아이 결혼식", "결혼", "2026-05-16", "라온컨벤션")),
                listOf(
                    Schedule(1, 1, "큰딸 결혼식", "결혼", "2027-01-16", "13:30", "더채플 웨딩홀 3층"),
                    Schedule(2, 6, "부친상", "장례", "2027-01-01", "07:00", "한빛병원 장례식장 2호실"),
                ),
            ),
            TODAY,
        )
        private val empty = Book(Ledger(), TODAY)
        private val settings = Settings(myName = "홍길동", myGroup = "대성산업 영업부", backupUri = "x", backupName = "경조사 장부 백업.json", lastBackupAt = 1798677000000)
        private val pickers = FilePickers({}, {}, {})
        private val table = "이름,날짜,종류,금액,관계\n김민수,2024.5.20,결혼,10만원,회사\n이영희,2023.11.4,부친상,5만원,친구\n박철수,언젠가,결혼,5만원,회사"

        private fun ledger(b: Book) = @Composable { LedgerScreen(b, settings, go) {} }
        private fun record(id: Int = 0, person: Int = 0, d: Direction = g) = @Composable { RecordScreen(book, actions, go, id, person, d, 0) }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun shots() = listOf(
            Shot("01-ledger", tab = Tab.LEDGER, content = ledger(book)),
            Shot("02-ledger-dark", dark = true, tab = Tab.LEDGER, content = ledger(book)),
            Shot("03-ledger-big-font", SMALL, font = 1.6f, tab = Tab.LEDGER, content = ledger(book)),
            Shot("04-ledger-tablet", TABLET, tab = Tab.LEDGER, content = ledger(book)),
            Shot("05-first-run", tab = Tab.LEDGER, content = ledger(empty)),
            Shot("06-record-new", content = record()),
            Shot("07-record-person", content = record(person = 1)),
            Shot("08-record-edit-dark", dark = true, content = record(id = 5)),
            Shot("09-record-big-font", SMALL, font = 1.6f, content = record(person = 1)),
            Shot("10-people", tab = Tab.PEOPLE) { PeopleScreen(book, go) },
            Shot("11-person") { PersonScreen(book, actions, go, 1) },
            Shot("12-person-edit") { PersonEditScreen(book, actions, go, 1) },
            Shot("13-hosts", tab = Tab.HOST) { HostListScreen(book, go) },
            Shot("14-hosts-empty", tab = Tab.HOST) { HostListScreen(empty, go) },
            Shot("15-host") { HostScreen(book, actions, go, 1) {} },
            Shot("16-host-first") { HostScreen(Book(book.ledger.copy(records = emptyList()), TODAY), actions, go, 1) {} },
            Shot("17-envelope") { EnvelopeScreen(settings, actions, go, "결혼") },
            Shot("18-envelope-dark", dark = true) { EnvelopeScreen(settings, actions, go, "장례") },
            Shot("19-stats") { StatsScreen(book, go) },
            Shot("20-more", tab = Tab.MORE) { MoreScreen(book, settings, actions, go, pickers, true) },
            Shot("21-more-big-font", SMALL, font = 1.6f, tab = Tab.MORE) { MoreScreen(book, Settings(), actions, go, pickers, false) },
            Shot("22-schedule-new") { ScheduleScreen(book, actions, go, 0, 0, null) {} },
            Shot("23-schedule-edit") { ScheduleScreen(book, actions, go, 1, 0, null) {} },
            Shot("24-import-start") { ImportScreen(null, actions, go) {} },
            Shot("25-import-preview") { ImportScreen(ImportState("축의금 정리.csv", g, TableImport.read(table.toByteArray(), g, TODAY)), actions, go) {} },
        )
    }
}
