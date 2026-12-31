package com.jeiel.daddygifttracker.ui.screens

import androidx.navigation.NavController
import com.jeiel.daddygifttracker.data.Direction

/** 화면 이동. 경로 문자열을 이 파일 밖에서 만들지 않는다. */
open class Navigator(private val nav: NavController?) {
    private fun to(route: String) { nav?.navigate(route) { launchSingleTop = true } }

    fun back() { nav?.popBackStack() }
    fun record(id: Int = 0, personId: Int = 0, direction: Direction = Direction.GIVEN, scheduleId: Int = 0) =
        to("record?id=$id&person=$personId&direction=${direction.name}&schedule=$scheduleId")
    fun schedule(id: Int = 0, personId: Int = 0) = to("schedule?id=$id&person=$personId")
    fun person(id: Int) = to("person/$id")
    fun editPerson(id: Int = 0) = to("person/edit?id=$id")
    fun host(id: Int) = to("host/$id")
    fun editHost(id: Int = 0) = to("host/edit?id=$id")
    fun envelope(kind: String = "") = to("envelope?kind=$kind")
    fun stats() = to("stats")
    fun import() = to("import")
    fun more() = tab(Tab.MORE)

    fun tab(tab: Tab) {
        nav?.navigate(tab.route) {
            popUpTo(Tab.LEDGER.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

enum class Tab(val route: String, val label: String) {
    LEDGER("ledger", "장부"), PEOPLE("people", "사람"), HOST("hosts", "내 행사"), MORE("more", "더보기")
}
