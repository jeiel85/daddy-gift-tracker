package com.jeiel.daddygifttracker.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Confirm
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerViewModel
import kotlinx.coroutines.flow.collectLatest

private val TABLE_TYPES = arrayOf(
    "text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream",
)

@Composable
fun AppScreen(vm: LedgerViewModel) {
    val loaded by vm.book.collectAsStateWithLifecycle()
    val book = loaded ?: return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val restore by vm.restoreRequest.collectAsStateWithLifecycle()
    val canUndoRestore by vm.canUndoRestore.collectAsStateWithLifecycle()
    val shared by vm.sharedText.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val go = remember(nav) { Navigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    var exportHost by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        // 이어서 적을 때 앞 알림이 끝나기를 기다리지 않고 바로 새 것으로 바꾼다.
        vm.notices.collectLatest { notice ->
            val result = snackbar.showSnackbar(notice.text, if (notice.undo == null) null else "되돌리기", duration = if (notice.undo == null) SnackbarDuration.Short else SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::chooseBackupFile) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openBackup) }
    val openTable = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openImport) }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { vm.exportCsv(it, exportHost.takeIf { id -> id > 0 }) }
    }
    fun launch(action: () -> Unit) { runCatching(action).onFailure { vm.notify("파일을 고르는 앱이 없어요") } }
    val pickers = FilePickers(
        createBackup = { launch { createBackup.launch("경조사 장부 백업.json") } },
        openBackup = { launch { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } },
        exportCsv = { exportHost = 0; launch { exportCsv.launch("경조사 장부 ${Days.today()}.csv") } },
    )
    AskNotifications(book)

    val entry by nav.currentBackStackEntryAsState()
    // 공유로 앱이 새로 켜진 때는 첫 화면이 놓인 뒤에야 옮겨 갈 수 있다.
    val ready = entry != null
    LaunchedEffect(shared, ready) { if (shared != null && ready) go.schedule() }
    val tab = Tab.entries.firstOrNull { it.route == entry?.destination?.route }
    Scaffold(
        containerColor = LocalInk.current.paper,
        // 적는 화면에서는 맨 아래 '저장' 단추를 가리지 않게 그 위에 띄운다.
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = if (tab == null) 84.dp else 0.dp)) },
        bottomBar = { if (tab != null) Tabs(tab, go::tab) },
        floatingActionButton = { if ((tab == Tab.LEDGER && !book.ledger.isEmpty) || tab == Tab.PEOPLE) AddButton(go) },
    ) { padding ->
        NavHost(
            nav, Tab.LEDGER.route, Modifier.padding(padding).fillMaxSize(),
            enterTransition = { if (targetState.destination.route in TAB_ROUTES) EnterTransition.None else fadeIn() },
            exitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else fadeOut() },
        ) {
            composable(Tab.LEDGER.route) { LedgerScreen(book, settings, go, pickers.openBackup) }
            composable(Tab.PEOPLE.route) { PeopleScreen(book, go) }
            composable(Tab.HOST.route) { HostListScreen(book, go) }
            composable(Tab.MORE.route) { MoreScreen(book, settings, vm, go, pickers, canUndoRestore) }
            composable(
                "record?id={id}&person={person}&direction={direction}&schedule={schedule}",
                listOf(int("id"), int("person"), int("schedule"), navArgument("direction") { type = NavType.StringType; defaultValue = Direction.GIVEN.name }),
            ) {
                RecordScreen(book, vm, go, it.int("id"), it.int("person"), Direction.valueOf(it.arguments?.getString("direction") ?: Direction.GIVEN.name), it.int("schedule"))
            }
            composable("schedule?id={id}&person={person}", listOf(int("id"), int("person"))) {
                ScheduleScreen(book, vm, go, it.int("id"), it.int("person"), shared) { vm.sharedText.value = null }
            }
            composable("person/{id}", listOf(int("id", false))) { PersonScreen(book, vm, go, it.int("id")) }
            composable("person/edit?id={id}", listOf(int("id"))) { PersonEditScreen(book, vm, go, it.int("id")) }
            composable("host/{id}", listOf(int("id", false))) {
                HostScreen(book, vm, go, it.int("id")) { event -> exportHost = event.id; launch { exportCsv.launch("${event.title} 명단.csv") } }
            }
            composable("host/edit?id={id}", listOf(int("id"))) { HostEditScreen(book, vm, go, it.int("id")) }
            composable("envelope?kind={kind}", listOf(navArgument("kind") { defaultValue = "" })) {
                EnvelopeScreen(settings, vm, go, it.arguments?.getString("kind").orEmpty())
            }
            composable("stats") { StatsScreen(book, go) }
            composable("import") { ImportScreen(importState, vm, go) { launch { openTable.launch(TABLE_TYPES) } } }
        }
    }

    restore?.let { request ->
        Confirm(
            "이 백업으로 되살릴까요?",
            "${request.fileName}\n사람 ${request.ledger.people.size}명, 기록 ${request.ledger.records.size}건, 내 행사 ${request.ledger.hostEvents.size}개\n\n" +
                if (book.ledger.isEmpty) "지금 장부는 비어 있어요." else "지금 장부의 기록 ${book.ledger.records.size}건은 이 백업으로 바뀌어요. '더보기'에서 되돌릴 수 있어요.",
            "되살리기", vm::confirmRestore, vm::cancelRestore,
        )
    }
}

private val TAB_ROUTES = Tab.entries.map { it.route }

private fun int(name: String, optional: Boolean = true) = navArgument(name) { type = NavType.IntType; if (optional) defaultValue = 0 }

private fun androidx.navigation.NavBackStackEntry.int(name: String) = arguments?.getInt(name) ?: 0

@Composable
fun Tabs(selected: Tab, onSelect: (Tab) -> Unit) {
    val ink = LocalInk.current
    Column {
        HorizontalDivider(color = ink.line)
        NavigationBar(containerColor = ink.paper, tonalElevation = 0.dp) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    tab == selected, { onSelect(tab) },
                    icon = {
                        Icon(when (tab) { Tab.LEDGER -> AppIcons.Ledger; Tab.PEOPLE -> AppIcons.People; Tab.HOST -> AppIcons.Envelope; Tab.MORE -> AppIcons.More }, null)
                    },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ink.ink, selectedTextColor = ink.ink, indicatorColor = ink.fill,
                        unselectedIconColor = ink.soft, unselectedTextColor = ink.soft,
                    ),
                )
            }
        }
    }
}

@Composable
fun AddButton(go: Navigator) {
    var open by remember { mutableStateOf(false) }
    Box {
        // 이 단추는 text를 화면 읽기에 넘기지 않아 아이콘에 이름을 붙인다.
        ExtendedFloatingActionButton(
            text = { Text("기록하기", style = MaterialTheme.typography.labelLarge) }, icon = { Icon(AppIcons.Plus, "기록하기") },
            onClick = { open = true }, shape = RoundedCornerShape(12.dp), containerColor = LocalInk.current.ink, contentColor = LocalInk.current.onInk,
        )
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("보낸 돈", style = MaterialTheme.typography.bodyLarge) }, { open = false; go.record() })
            DropdownMenuItem({ Text("받은 돈", style = MaterialTheme.typography.bodyLarge) }, { open = false; go.record(direction = Direction.RECEIVED) })
            DropdownMenuItem({ Text("다가오는 경조사", style = MaterialTheme.typography.bodyLarge) }, { open = false; go.schedule() })
        }
    }
}

/** 알릴 일이 처음 생겼을 때 한 번만 묻는다. 켜자마자 묻지 않는다. */
@Composable
private fun AskNotifications(book: Book) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    val needed = book.ledger.schedules.any { !it.isDone } || book.ledger.people.any { it.birthday.isNotBlank() }
    LaunchedEffect(needed) {
        // 이미 허용했거나 두 번 거절한 기기에서는 시스템이 창을 띄우지 않고 바로 답한다.
        if (needed && !asked) { asked = true; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
