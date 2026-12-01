package jp.hayashida.musecal

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields

// ---------- 定数 ----------

/** スクロール範囲の起点（日曜）。2024-12-29 〜 約6年分。 */
private val BASE_SUNDAY: LocalDate = LocalDate.of(2024, 12, 29)
private const val WEEK_COUNT = 52 * 6
private const val VISIBLE_WEEKS = 6

private fun sundayOf(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value % 7).toLong())
private fun weekIndexOf(d: LocalDate): Int =
    (ChronoUnit.DAYS.between(BASE_SUNDAY, sundayOf(d)) / 7).toInt().coerceIn(0, WEEK_COUNT - 1)
private fun weekStartOf(index: Int): LocalDate = BASE_SUNDAY.plusWeeks(index.toLong())

class MainActivity : ComponentActivity() {
    /** 現在日。固定せず、画面復帰・日付変更・時刻/タイムゾーン変更のたびに取り直す（T-102）。 */
    private val today = mutableStateOf(LocalDate.now())

    private fun refreshToday() {
        val now = LocalDate.now()
        if (today.value != now) today.value = now
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x8010141C.toInt()),
        )
        // 保存済みアカウントの読み出しをメインスレッドから外し、Composition の準備と並行する。
        var auth by mutableStateOf<CalendarAuth?>(null)
        lifecycleScope.launch {
            auth = withContext(Dispatchers.IO) { CalendarAuth(applicationContext) }
        }

        // 画面が見えている間だけ：①開始（復帰）時に取り直す ②次の0時に取り直す ③端末の日付・時刻・TZ変更通知で取り直す
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) = refreshToday()
                }
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
                ContextCompat.registerReceiver(this@MainActivity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                try {
                    while (true) {
                        refreshToday()
                        val now = ZonedDateTime.now()
                        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                        delay(Duration.between(now, nextMidnight).toMillis() + 500)
                    }
                } finally {
                    unregisterReceiver(receiver)
                }
            }
        }

        setContent {
            MuseCalTheme {
                auth?.let { MuseCalRoot(it, today) }
            }
        }
    }
}

/**
 * V1-1: サインイン状態で画面を出し分ける入口。
 * 未サインイン時はサンプル予定を一切出さず、サインイン案内だけを出す（V1-5 の未ログイン画面を兼ねる）。
 * サインイン済みなら月表示に実データ（V1-3: events.list）を出す。取得失敗時はキャッシュ・保持分を表示する。
 */
@Composable
internal fun MuseCalRoot(
    auth: CalendarAuth,
    todayState: State<LocalDate>,
    authorize: suspend () -> CalendarAuth.CalendarAccess = auth::authorizeCalendar,
) {
    val account by auth.account.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // V1-2: calendarList から対応づけた下部タブ。取得できるまでは空（サンプルのタブで実データを装わない）。
    var writableTabs by remember { mutableStateOf<List<CalendarTab>>(emptyList()) }
    var editScope by remember { mutableStateOf(EditScope.THIS_EVENT) }
    var editReady by remember { mutableStateOf(true) }
    var seriesInstance by remember { mutableStateOf<CalEvent?>(null) }
    var editingEvent by remember { mutableStateOf<CalEvent?>(null) }
    var editor by remember { mutableStateOf<EventDraft?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var tabs by remember { mutableStateOf<List<CalendarTab>>(emptyList()) }

    // 取得要求をアカウントに紐づける札。結果は「札が最新」かつ「今もそのアカウントでサインイン中」のときだけ反映する
    // （A の取得中にサインアウト → B へサインイン、で遅れて返った A の結果が B のタブを上書きしないように）。
    val gate = remember { AccountRequestGate() }
    // 同意画面を出している間の札（同意画面の結果はこの札の要求として扱う）。
    var consentTicket by remember { mutableStateOf<AccountRequestGate.Ticket?>(null) }
    fun isCurrent(ticket: AccountRequestGate.Ticket) = gate.isCurrent(ticket, auth.account.value?.email)

    // V1-3: 予定。表示中の6週ウィンドウごとに取得し、アカウント別に永続化する。
    // 取得失敗時もキャッシュ・保持分を表示し続ける。
    val store = remember { EventWindowStore() }
    val cache = remember { EventCache(java.io.File(context.filesDir, "event-cache")) }
    val cacheIo = remember { kotlinx.coroutines.sync.Mutex() }
    var dataEmail by remember { mutableStateOf<String?>(null) }
    var fetchedAt by remember { mutableStateOf<java.time.Instant?>(null) }
    var fetchErrors by remember { mutableStateOf<Map<EventWindow?, String>>(emptyMap()) }
    val fetchError = fetchErrors.values.firstOrNull()
    var accessing by remember { mutableStateOf(false) }
    var startupRefresh by remember { mutableStateOf(false) }
    var retrySeq by remember { mutableStateOf(0L) }

    var events by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
    // 今のアカウントの札（予定の取得もこの札で結果を判定する）。サインアウトで null。
    var activeTicket by remember { mutableStateOf<AccountRequestGate.Ticket?>(null) }
    // 月表示が今見ている週（各週の日曜）。スクロールが止まるたびに MuseCalApp から届く。
    // 同じ週での再停止でも取得判定をやり直すよう、停止ごとに番号を進める（失敗したウィンドウの取り直し）。
    var visibleWeeks by remember { mutableStateOf<List<LocalDate>>(emptyList()) }
    var scrollStopSeq by remember { mutableStateOf(0L) }

    // V1-4: 今すぐ同期の実行状態。syncSeq はアカウント切替で進め、古い同期の後始末を無視する。
    var syncing by remember { mutableStateOf(false) }
    var syncSeq by remember { mutableStateOf(0L) }

    // トークンは保存せず、取得のたびに取り直す（認可済みなら無言で返る）。取れなければ理由つきで失敗にする。
    suspend fun calendarToken(): String = when (val access = authorize()) {
        is CalendarAuth.CalendarAccess.Granted -> access.accessToken
        is CalendarAuth.CalendarAccess.ConsentRequired -> throw SecurityException("再度の許可が必要です")
        is CalendarAuth.CalendarAccess.Failed -> throw IOException(access.error.message, access.error)
    }

    // 1つのカレンダーでも失敗したらそのウィンドウは反映しない（一部だけ出して「予定が無い」と誤解させないため）
    suspend fun fetchAllTabs(token: String, tabsSnapshot: List<CalendarTab>, window: EventWindow, zone: ZoneId) =
        coroutineScope {
            tabsSnapshot.map { tab -> async { EventsApi.fetchWindow(token, tab, window, zone) } }.awaitAll().flatten()
        }

    // 認可が返った時点で古くなった要求（アカウント切替・サインアウト・タブの取り直し）は通信せずに打ち切る。
    // 取り消しとして finish に渡るので、失敗としては見せない。
    fun checkStillCurrent(ticket: AccountRequestGate.Ticket, p: EventWindowStore.Pending) {
        if (!isCurrent(ticket) || store.generation != p.generation) throw kotlinx.coroutines.CancellationException("stale")
    }

    fun showFetchFailure(e: Throwable, key: EventWindow? = null) {
        fetchErrors = fetchErrors + (key to fetchFailureMessage(e))
    }

    fun persistSuccess(ticket: AccountRequestGate.Ticket, windows: List<EventWindow>) {
        events = store.merged()
        fetchErrors = fetchErrors.withoutSuccessfulWindows(windows)
        fetchedAt = store.lastFetchedAt
        val entry = EventCache.Entry(tabs, store.snapshot())
        scope.launch {
            cacheIo.lock()
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    cache.write(ticket.accountEmail, entry)
                }
            } catch (_: Exception) {
                Toast.makeText(context, "キャッシュを保存できませんでした", Toast.LENGTH_LONG).show()
            } finally { cacheIo.unlock() }
        }
    }

    // スクロール由来の取得。markInFlight は呼び出し元のループの中で同期的に済ませる（続けて取得判定するため）。
    fun fetchEventWindow(ticket: AccountRequestGate.Ticket, tabsSnapshot: List<CalendarTab>, window: EventWindow) {
        val pending = store.markInFlight(window)
        val zone = ZoneId.systemDefault()
        scope.launch {
            val result = runCatching {
                val token = calendarToken()
                checkStillCurrent(ticket, pending)
                fetchAllTabs(token, tabsSnapshot, window, zone)
            }
            // アカウント切替・サインアウト・タブの取り直し・同じ窓への新しい要求の後に返った結果は捨てる（成功・失敗とも）
            when (val o = store.finish(pending, result, zone, isCurrent(ticket))) {
                EventWindowStore.Outcome.Applied -> persistSuccess(ticket, listOf(window))
                is EventWindowStore.Outcome.Failed -> showFetchFailure(o.error, window)
                EventWindowStore.Outcome.Discarded -> if (isCurrent(ticket) && pending.generation == store.generation) retrySeq++
            }
        }
    }

    // V1-5c 再試行・今すぐ同期: 表示中の週と失敗した窓を、取得済みでも取り直す（スクロール停止時の「取得済みなら取らない」を通らない）。
    // 取得・反映はスクロール由来と同じ経路（札・世代・窓ごとの要求番号）。失敗しても表示中の予定は消さない。
    fun syncNow(extra: List<EventWindow> = emptyList()) {
        val ticket = activeTicket ?: return
        if ((syncing && extra.isEmpty()) || accessing || tabs.isEmpty() || !isCurrent(ticket)) return
        val windows = (windowsToRefresh(visibleWeeks, fetchErrors.keys.filterNotNull()) + extra).distinct()
        if (windows.isEmpty()) return
        val tabsSnapshot = tabs
        val zone = ZoneId.systemDefault()
        val pendings = windows.map(store::markInFlight)
        val seq = ++syncSeq
        syncing = true
        scope.launch {
            try {
                val token = runCatching { calendarToken() }
                val outcomes = coroutineScope {
                    pendings.map { p ->
                        async {
                            p to runCatching {
                                checkStillCurrent(ticket, p)
                                fetchAllTabs(token.getOrThrow(), tabsSnapshot, p.window, zone)
                            }
                        }
                    }.awaitAll()
                }.map { (p, r) -> store.finish(p, r, zone, isCurrent(ticket)) }
                if (outcomes.any { it == EventWindowStore.Outcome.Applied }) persistSuccess(
                    ticket, pendings.zip(outcomes).filter { it.second == EventWindowStore.Outcome.Applied }.map { it.first.window },
                )
                if (outcomes.any { it == EventWindowStore.Outcome.Discarded } && isCurrent(ticket)) retrySeq++
                if (seq != syncSeq) return@launch
                pendings.zip(outcomes).forEach { (p, outcome) ->
                    if (outcome is EventWindowStore.Outcome.Failed) showFetchFailure(outcome.error, p.window)
                }
            } finally {
                if (seq == syncSeq) syncing = false
            }
        }
    }

    fun loadCalendarList(ticket: AccountRequestGate.Ticket, accessToken: String) {
        scope.launch {
            val result = runCatching { CalendarListApi.fetchAll(accessToken) }
            if (!isCurrent(ticket)) return@launch   // 古い要求の結果（成功・失敗とも）は捨てる
            accessing = false
            result
                .onSuccess {
                    fetchErrors = fetchErrors - null
                    writableTabs = writableCalendars(it)
                    val updated = mapCalendarTabs(it)
                    if (tabs != updated) {
                        store.reset()
                        // Keep the displayed cache until a replacement succeeds.
                    }
                    tabs = updated
                    startupRefresh = true
                    retrySeq++
                }
                .onFailure {
                    showFetchFailure(it)
                }
        }
    }

    // Calendar 認可の同意画面（AuthorizationClient の resolution）の結果受け口。
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val ticket = consentTicket
        consentTicket = null
        if (ticket == null || !isCurrent(ticket)) return@rememberLauncherForActivityResult
        val token = if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            runCatching { auth.authorizationResultFromIntent(result.data!!).accessToken }.getOrNull()
        } else null
        if (token != null) {
            loadCalendarList(ticket, token)
        } else {
            accessing = false
            fetchErrors = fetchErrors + (null to "カレンダーへのアクセスが必要です。再試行を押して、読み取りを許可してください。")
        }
    }

    fun requestCalendarAccess(ticket: AccountRequestGate.Ticket) {
        accessing = true
        scope.launch {
            val access = authorize()
            if (!isCurrent(ticket)) return@launch
            when (access) {
                // トークンは保存せず、その場の取得にだけ使う（V1-3 以降も取得のたびに取り直す）。
                is CalendarAuth.CalendarAccess.Granted -> loadCalendarList(ticket, access.accessToken)
                is CalendarAuth.CalendarAccess.ConsentRequired -> {
                    consentTicket = ticket
                    consentLauncher.launch(IntentSenderRequest.Builder(access.intentSender).build())
                }
                is CalendarAuth.CalendarAccess.Failed -> {
                    accessing = false
                    showFetchFailure(access.error)
                }
            }
        }
    }

    val current = account
    val cachedMonthLaidOut = remember(current?.email) { CompletableDeferred<Unit>() }
    // サインイン済みのアカウントが決まるたびに（サインイン直後・再起動時）カレンダー一覧を取り直す。
    // 認可済みなら同意画面は出ずにトークンが返る。サインアウトしたらタブを消し、進行中の要求の札を無効にする。
    LaunchedEffect(current?.email) {
        editingEvent = null
        editor = null
        saveError = null
        saving = false
        writableTabs = emptyList()
        tabs = emptyList()
        // V1-4a: 同期の表示は前のアカウントのものなので消す（進行中の同期の後始末は seq で無視される）
        syncSeq++
        syncing = false
        accessing = false
        startupRefresh = false
        fetchErrors = emptyMap()
        fetchedAt = null
        dataEmail = null
        store.reset()
        events = emptyList()
        val email = current?.email
        if (email == null) {
            gate.invalidate()
            activeTicket = null
        } else {
            val ticket = gate.begin(email)
            activeTicket = ticket
            cacheIo.lock()
            val cached = try {
                withContext(Dispatchers.IO) {
                    cache.read(email)?.let { it to it.snapshot.merged() }
                }
            } finally { cacheIo.unlock() }
            if (!isCurrent(ticket)) return@LaunchedEffect
            if (cached != null) {
                val (entry, mergedEvents) = cached
                store.restore(entry.snapshot)
                tabs = entry.tabs
                events = mergedEvents
                fetchedAt = store.lastFetchedAt
                accessing = true
            }
            dataEmail = email
            // キャッシュ入り月グリッドの最初のレイアウトまで待ってから認可を始める。
            if (cached != null) cachedMonthLaidOut.await()
            if (isCurrent(ticket)) requestCalendarAccess(ticket)
        }
    }
    // V1-3: アカウントかタブが変わったら予定を捨てて取り直す。表示中の週が取得済み・取得中の範囲から
    // はみ出したら、はみ出した最初の週から6週分を取る（1回のスクロールで足りない分は続けて取る）。
    LaunchedEffect(activeTicket, tabs, visibleWeeks, scrollStopSeq, retrySeq, dataEmail, accessing) {
        val ticket = activeTicket ?: return@LaunchedEffect
        // 一覧の結果が出るまで待ち、起動時にキャッシュのタブで同じ窓を先行取得しない。
        if (accessing || null in fetchErrors || dataEmail != current?.email ||
            tabs.isEmpty() || !isCurrent(ticket)
        ) return@LaunchedEffect
        if (startupRefresh && visibleWeeks.isNotEmpty()) {
            startupRefresh = false
            windowsToRefresh(visibleWeeks, fetchErrors.keys.filterNotNull()).forEach { fetchEventWindow(ticket, tabs, it) }
        }
        while (true) {
            val w = windowToFetch(visibleWeeks, store.coveredWeeks()) ?: break
            fetchEventWindow(ticket, tabs, w)
        }
    }
    if (current == null) {
        SignInScreen(auth) {}
    } else if (dataEmail == current.email) {
      // キャッシュを使えるか分かってから月グリッドを組み立て、空の週を先に描画しない。
      Box {
        MuseCalApp(
            events, todayState,
            accountEmail = current.email,
            onSignOut = { scope.launch { auth.signOut() } },
            tabs = tabs,
            onEvent = { event ->
                saveError = null
                editingEvent = event
                seriesInstance = event
                editScope = EditScope.THIS_EVENT
                editReady = true
                editor = event.toDraft()
            },
            onCreate = { date ->
                editingEvent = null
                seriesInstance = null
                editReady = true
                editor = newEventDraft(date, writableTabs.firstOrNull()?.calendarId.orEmpty())
                saveError = null
            },
            onVisibleWeeksChange = { weeks ->
                visibleWeeks = weeks
                scrollStopSeq++
                // 表示中の週は LazyColumn がレイアウトを完了してから通知される。
                if (!cachedMonthLaidOut.isCompleted) cachedMonthLaidOut.complete(Unit)
            },
            failure = fetchError?.let {
                FetchFailureUi(it, fetchedAt, syncing || accessing) {
                    if (!syncing && !accessing) {
                        val ticket = activeTicket
                        // 取得中の ConsentRequired / 401 / 403 でも同意フローへ戻れるようにする。
                        if (ticket != null) requestCalendarAccess(ticket)
                    }
                }
            },
            sync = SyncUi(
                fetchedAt = fetchedAt,
                syncing = syncing || accessing,
                enabled = tabs.isNotEmpty() && visibleWeeks.isNotEmpty(),
                onSyncNow = { syncNow() },
            ),
        )
        // DS-2: 編集画面は下から少し持ち上がりながら現れ（Emphasized Decelerate）、閉じるときは短く沈んで消える
        // （Emphasized Accelerate）。下の月表示はそのまま残し、透けて見えることで「月から開いた」つながりを示す。
        // 退場中の編集画面は操作を受け付けない（保存の二重送信を防ぐ）。寸法は補間しない。
        AnimatedContent(
            targetState = editor,
            contentKey = { it != null },
            transitionSpec = {
                (slideInVertically(tween(Motion.Medium4, easing = Motion.EmphasizedDecelerate)) { h -> h / 12 } +
                    fadeIn(tween(Motion.Medium1, easing = Motion.EmphasizedDecelerate)))
                    .togetherWith(
                        slideOutVertically(tween(Motion.Short4, easing = Motion.EmphasizedAccelerate)) { h -> h / 12 } +
                            fadeOut(tween(Motion.Short4, easing = Motion.EmphasizedAccelerate)),
                    )
                    .using(null)
            },
            label = "editor",
        ) { shownDraft ->
        if (shownDraft != null) Box {
        EventEditor(shownDraft, (writableTabs + tabs.filter { it.calendarId == editingEvent?.calendarId }).distinctBy { it.calendarId }, saving, saveError,
            editing = editingEvent != null,
            readOnly = editingEvent?.let { e -> e.eventId == null || writableTabs.none { it.calendarId == e.calendarId } } ?: false,
            calendarLocked = editingEvent?.recurringEventId != null,
            editScope = editScope,
            editReady = editReady,
            onEditScope = seriesInstance?.takeIf { it.recurringEventId != null }?.let { instance -> { selected ->
                val ticket = activeTicket
                if (ticket != null && isCurrent(ticket) && !saving) {
                    editScope = selected
                    saveError = null
                    editReady = false
                    if (selected == EditScope.THIS_EVENT) {
                        editingEvent = instance
                        editor = instance.toDraft()
                        editReady = true
                    } else {
                        saving = true
                        scope.launch {
                            try {
                                val token = calendarToken()
                                if (!isCurrent(ticket)) return@launch
                                require(writableTabs.any { it.calendarId == instance.calendarId })
                                val master = EventsApi.fetchEvent(token, instance, selected, ZoneId.systemDefault())
                                if (isCurrent(ticket)) {
                                    editingEvent = master
                                    editor = master.toDraft()
                                    editReady = true
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (isCurrent(ticket)) saveError = "マスター予定を取得できませんでした。" + fetchFailureMessage(e)
                            } finally {
                                if (isCurrent(ticket)) saving = false
                            }
                        }
                    }
                }
            } },
            recurringDeletion = seriesInstance?.recurringEventId != null,
            deleteTitle = (seriesInstance ?: editingEvent)?.title.orEmpty(),
            onDelete = (seriesInstance ?: editingEvent)?.let { original -> { deleteScope ->
                val ticket = activeTicket
                val id = deletionEventId(original, writableTabs.any { it.calendarId == original.calendarId }, true, deleteScope)
                if (ticket != null && isCurrent(ticket) && !saving && editReady && id != null && editor != null) {
                    saving = true
                    saveError = null
                    scope.launch {
                        try {
                            val token = calendarToken()
                            if (!isCurrent(ticket)) return@launch
                            require(writableTabs.any { it.calendarId == original.calendarId })
                            EventsApi.delete(token, original.calendarId, id)
                            if (isCurrent(ticket)) {
                                editor = null
                                syncNow((store.snapshot().windows.keys.map { EventWindow(it) } + EventWindow(sundayOf(original.startDate))).distinct())
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (isCurrent(ticket)) saveError = "削除できませんでした。" + writeFailureMessage(e).replace("保存", "削除") + "「予定を削除」から再試行してください。"
                        } finally {
                            if (isCurrent(ticket)) saving = false
                        }
                    }
                }
            } },
            onCancel = { editor = null },
            onSave = { draft ->
                val ticket = activeTicket
                if (ticket != null && isCurrent(ticket) && !saving && editReady && editor != null) {
                    saving = true
                    saveError = null
                    scope.launch {
                        var movedCalendar = false
                        try {
                            val token = calendarToken()
                            if (!isCurrent(ticket)) return@launch
                            require(writableTabs.any { it.calendarId == draft.calendarId })
                            val original = editingEvent
                            if (original == null) EventsApi.insert(token, draft, ZoneId.systemDefault())
                            else {
                                require(writableTabs.any { it.calendarId == original.calendarId })
                                val target = if (draft.calendarId != original.calendarId) {
                                    val moved = EventsApi.move(token, original, draft.calendarId)
                                    if (!isCurrent(ticket)) return@launch
                                    movedCalendar = true
                                    seriesInstance = null
                                    editingEvent = moved // 更新失敗時の再試行も移動先を使う
                                    syncNow((if (editScope == EditScope.ALL_EVENTS) store.snapshot().windows.keys.map { EventWindow(it) } else emptyList()) + EventWindow(sundayOf(original.startDate)))
                                    moved
                                } else original
                                EventsApi.update(token, target, draft, ZoneId.systemDefault())
                            }
                            if (isCurrent(ticket)) {
                                editor = null
                                syncNow((if (editScope == EditScope.ALL_EVENTS) store.snapshot().windows.keys.map { EventWindow(it) } else emptyList()) + listOfNotNull(EventWindow(sundayOf(draft.start.toLocalDate())), original?.let { EventWindow(sundayOf(it.startDate)) }))
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (isCurrent(ticket)) saveError = (if (movedCalendar) "カレンダーの移動は完了しました。項目の保存を再試行してください。" else "") + writeFailureMessage(e)
                        } finally {
                            if (isCurrent(ticket)) saving = false
                        }
                    }
                }
            })
        if (transition.targetState == EnterExitState.PostExit) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            })
        }
        }
        }
      }
    }
}

/** V1-1 / V1-5: 未サインイン時の案内画面。アプリ名・説明・「Google でログイン」ボタンだけを出す。 */
/* internal: EM-1 のスクショテスト（ScreenshotTest）から直接描画して固定するため */
@Composable
internal fun SignInScreen(auth: CalendarAuth, onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var signingIn by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.surface).navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().background(colors.surfaceContainer).statusBarsPadding()
                .heightIn(min = 56.dp).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("MuseCal", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(horizontal = 32.dp).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Google カレンダー連携", style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Google アカウントでログインすると、カレンダーの予定を表示・編集できます。",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        val act = activity ?: return@Button
                        signingIn = true
                        error = null
                        scope.launch {
                            val result = auth.signIn(act)
                            signingIn = false
                            result.fold(
                                onSuccess = { onSignedIn() },
                                onFailure = { e ->
                                    // キャンセルはエラーとして見せない
                                    if (e !is GetCredentialCancellationException) {
                                        error = "ログインできませんでした: ${e.message}"
                                    }
                                },
                            )
                        }
                    },
                    enabled = !signingIn && activity != null,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(disabledContentColor = colors.onSurfaceVariant),
                ) {
                    Text(if (signingIn) "ログイン中…" else "Google でログイン")
                }
                error?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.error, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** 6週間表示のためのコンパクトな文字組み。Chrome と同じ書体で行間を詰める。 */
private data class GridTypography(val date: TextStyle, val event: TextStyle, val annotation: TextStyle)

private class GridMetrics(
    val measurer: TextMeasurer,
    density: Density,
    widthPx: Float,
    rowHPx: Float,
    val type: GridTypography,
) {
    val px1 = density.density
    val cellW = widthPx / 7f
    private val eventHeight = measurer.measure("あg", type.event, density = density).size.height
    val lineH = maxOf(14 * px1, eventHeight + 2 * px1)
    val dateH = maxOf(22 * px1,
        measurer.measure("30", type.date, density = density).size.height + 5 * px1)
    val cap = ((rowHPx - dateH) / lineH).toInt().coerceAtLeast(0)
}

@Composable
fun MuseCalApp(
    all: List<CalEvent>,
    todayState: State<LocalDate>,
    accountEmail: String,
    onSignOut: () -> Unit,
    /** V1-2: calendarList から対応づけた下部タブ（[mapCalendarTabs]）。 */
    tabs: List<CalendarTab>,
    /** V1-3: スクロールが止まるたびに（同じ週でも）、表示中の週（各週の日曜）を知らせる。予定の取得範囲の判定に使う。 */
    onVisibleWeeksChange: (List<LocalDate>) -> Unit = {},
    /** V1-4a: 今すぐ同期ボタンの状態。null ならボタンを出さない。 */
    sync: SyncUi? = null,
    failure: FetchFailureUi? = null,
    /** FE-1: 指定日で作成を始める。ヘッダー＋は選択中の日（無ければ今日）、日ポップアップの＋はその日。 */
    onCreate: ((LocalDate) -> Unit)? = null,
    onEvent: (CalEvent) -> Unit = {},
) {
    val context = LocalContext.current
    // OFF の ID だけ保存。calendarList 未取得時も復元し、キャッシュ表示にも適用する。
    val visibility = remember(context) { CalendarVisibilityPreferences(context) }
    var hidden by remember(accountEmail, visibility) {
        mutableStateOf(visibility.loadHidden(accountEmail))
    }
    val index = remember(all, hidden) { EventIndex(all, hidden) }

    // 初回だけ today の属する月へ。再コンポーズ・状態復元時は既存のスクロール位置を保つ。
    val initialMonth = remember { YearMonth.from(todayState.value) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = weekIndexOf(initialMonth.atDay(1)))
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    var popupDate by remember { mutableStateOf<LocalDate?>(null) }

    // 上端付近の週（半分以上隠れたら次の週）の土曜が属する月をヘッダーに出す。
    // ここ（MuseCalApp 本体）では値を読まない：読むと月が変わるたびに画面全体が再コンポーズされるため。
    // 読むのは見出し文字と、各週の描画（draw）だけ。
    val displayMonthState = remember {
        derivedStateOf {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            var i = listState.firstVisibleItemIndex
            if (first != null && listState.firstVisibleItemScrollOffset > first.size / 2) i += 1
            YearMonth.from(weekStartOf(i).plusDays(6))
        }
    }
    val visibleWeeksCallback by rememberUpdatedState(onVisibleWeeksChange)
    LaunchedEffect(listState) {
        // スクロール中は送らない（フリングや月送りのアニメーションの途中の週で取得を始めないため）。
        // 止まるたびに送る（同じ週でも。判定は ScrollStopDetector）
        val detector = ScrollStopDetector()
        snapshotFlow { listState.isScrollInProgress to listState.layoutInfo.visibleItemsInfo.map { it.index } }
            .collect { (scrolling, idx) ->
                detector.onState(scrolling, idx)?.let { visibleWeeksCallback(it.map(::weekStartOf)) }
            }
    }
    // 週行の高さ（行の高さ・端数を配る行数）。月送りの移動量を正確に積むために BoxWithConstraints から写す。
    val rowGeometry = remember { IntArray(2) }
    // DS-2: 月送りは M3 の Emphasized で、目的の月の第1週の上端へ減速しながら止める。
    // 遠い月（今日へ戻る等）は手前まで即時に飛び、途中の週を組み立てない。アニメーション無効なら即時に移る。
    fun scrollToMonth(m: YearMonth) {
        val target = weekIndexOf(m.atDay(1))
        scope.launch {
            val rowPx = rowGeometry[0]
            val extra = rowGeometry[1]
            if (coroutineContext.animationsDisabled() || rowPx <= 0) {
                listState.scrollToItem(target)
                return@launch
            }
            val plan = planMonthScroll(
                listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, target,
                rowHeight = { i -> rowPx + if (i % VISIBLE_WEEKS < extra) 1 else 0 },
            )
            plan.jumpTo?.let { listState.scrollToItem(it) }
            listState.animateScrollBy(plan.distancePx, tween(Motion.Long1, easing = Motion.Emphasized))
        }
    }

    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val weekdays = LocalWeekdayColors.current
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.fillMaxWidth().background(colors.surfaceContainer).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthArrow("‹", "前の月") { scrollToMonth(displayMonthState.value.minusMonths(1)) }
                MonthTitle({ displayMonthState.value }, Modifier.weight(1f))
                MonthArrow("›", "次の月") { scrollToMonth(displayMonthState.value.plusMonths(1)) }
                TextButton(onClick = { scrollToMonth(YearMonth.from(todayState.value)) },
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("今日") }
                if (onCreate != null) {
                    val source = remember { MutableInteractionSource() }
                    val scale = rememberPressScale(source)
                    IconButton(onClick = { onCreate(selected ?: todayState.value) }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        interactionSource = source) {
                        Icon(Icons.Filled.Add, contentDescription = "予定を作成", tint = colors.primary,
                            modifier = Modifier.scaled(scale))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(accountEmail, color = colors.onSurfaceVariant, style = type.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    sync?.fetchedAt?.let {
                        val time = it.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M/d HH:mm"))
                        // DS-2: 同期が成功して時刻が変わったことを、文字の入れ替わりで静かに知らせる。
                        Crossfade(time, animationSpec = tween(Motion.Medium2), label = "fetchedAt") { t ->
                            Text("最終取得 $t", color = colors.onSurfaceVariant, style = type.labelMedium)
                        }
                    }
                }
                sync?.let { SyncNowControl(it) }
                TextButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("サインアウト")
                }
            }
        }
        failure?.let {
            FetchFailureNotice(it)
            if (it.fetchedAt == null) return@Column
        }
        Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLow).padding(vertical = 5.dp)) {
            listOf("日", "月", "火", "水", "木", "金", "土").forEachIndexed { i, day ->
                Text(day, style = type.labelMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = weekdays.forColumn(i, colors.onSurfaceVariant))
            }
        }
        HorizontalDivider(color = colors.outlineVariant)

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer(cacheSize = 512)
            val widthPx = constraints.maxWidth.toFloat()
            val rowHPx = constraints.maxHeight / VISIBLE_WEEKS
            val extraPixels = constraints.maxHeight % VISIBLE_WEEKS
            SideEffect {
                rowGeometry[0] = rowHPx
                rowGeometry[1] = extraPixels
            }
            val gridType = remember(type) {
                GridTypography(
                    date = type.labelLarge.copy(fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, letterSpacing = 0.sp),
                    event = type.labelSmall.copy(fontWeight = FontWeight.Normal, lineHeight = 16.sp, letterSpacing = 0.sp),
                    annotation = type.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.sp),
                )
            }
            val metrics = remember(measurer, density, widthPx, rowHPx, gridType) {
                GridMetrics(measurer, density, widthPx, rowHPx.toFloat(), gridType)
            }
            val todayP = remember(todayState) { { todayState.value } }
            val selectedP = remember { { selected } }
            val monthP = remember { { displayMonthState.value } }
            val onDayClick = remember { { d: LocalDate -> selected = d; popupDate = d } }
            // 週ごとの描画内容のメモ。LazyColumn は画面外に出た週を破棄するので、戻ってきたときに測り直さないよう
            // ここに持つ。表示カレンダー（index）か寸法（metrics：画面サイズ・文字倍率）が変わったら作り直す。
            val renderCache = remember(index, metrics) { HashMap<LocalDate, WeekRender>() }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(count = WEEK_COUNT, key = { it }, contentType = { 0 }) { i ->
                    // 端数を6行に分配し、週境界では余分な7行目が覗かないようにする。
                    val rowHeight = rowHPx + if (i % VISIBLE_WEEKS < extraPixels) 1 else 0
                    val rowH = with(density) { rowHeight.toDp() }
                    WeekRow(
                        weekStart = weekStartOf(i), rowH = rowH, metrics = metrics, index = index, cache = renderCache,
                        today = todayP, selected = selectedP, displayMonth = monthP, onDayClick = onDayClick,
                        colors = colors, weekdays = weekdays,
                    )
                }
            }
        }

        CalendarTabBar(tabs, hidden) { id ->
            hidden = if (id in hidden) hidden - id else hidden + id
            visibility.saveHidden(accountEmail, hidden)
        }
    }

    // 予定を選んだときはポップアップを即時に閉じ、編集画面の出現（下からの入場）を遷移として見せる
    // （別ウィンドウのダイアログが編集画面の上に残って重なるのを避ける）。
    popupDate?.let { d ->
        key(d) {
            DayPopup(d, index.eventsOn(d), onEvent = { popupDate = null; onEvent(it) },
                onCreate = onCreate?.let { create -> { popupDate = null; create(d) } }) { popupDate = null }
        }
    }
}

/** V1-4a: 今すぐ同期ボタンに渡す状態。最終取得日時は自動・手動共通の成功日時（永続化）。 */
data class SyncUi(
    val syncing: Boolean,
    val enabled: Boolean,
    val onSyncNow: () -> Unit,
    val fetchedAt: java.time.Instant? = null,
)


@Composable
private fun SyncNowControl(s: SyncUi) {
    TextButton(
        onClick = s.onSyncNow, enabled = s.enabled && !s.syncing,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    ) {
        BusyLabel(s.syncing, busy = "同期中…", idle = "今すぐ同期")
    }
}

/** DS-2: 処理中の文言へ入れ替わり（クロスフェード）、処理中はゆっくり明滅する。 */
@Composable
internal fun BusyLabel(busyNow: Boolean, busy: String, idle: String) {
    Crossfade(busyNow, animationSpec = tween(Motion.Short4), label = "busyLabel") { b ->
        if (b) Text(busy, Modifier.alphaOf(rememberBusyAlpha(true))) else Text(idle)
    }
}

@Composable
private fun MonthTitle(month: () -> YearMonth, modifier: Modifier) {
    // DS-2: 月が変わると、進む向き（次の月は下から、前の月は上から）に少し滑りながら入れ替わる。
    // 大きさは固定（weight）で補間しないので、ヘッダーの配置は揺れない。
    AnimatedContent(
        targetState = month(), modifier = modifier,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInVertically(tween(Motion.Medium2, easing = Motion.EmphasizedDecelerate)) { h -> dir * h / 2 } +
                fadeIn(tween(Motion.Medium1, easing = Motion.EmphasizedDecelerate)))
                .togetherWith(
                    slideOutVertically(tween(Motion.Short3, easing = Motion.EmphasizedAccelerate)) { h -> -dir * h / 2 } +
                        fadeOut(tween(Motion.Short3, easing = Motion.EmphasizedAccelerate)),
                )
                .using(null)
        },
        label = "monthTitle",
    ) { m ->
        Text(
            "${m.year}年${m.monthValue}月", modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MonthArrow(symbol: String, label: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val scale = rememberPressScale(source)
    IconButton(
        onClick = onClick,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics {
            contentDescription = label
        },
        interactionSource = source,
    ) {
        Text(symbol, Modifier.scaled(scale), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    }
}

// ---------- 週1行の描画（T-105：事前計算＋1ノード描画） ----------
//
// v0 は週1行ごとに BoxWithConstraints（サブコンポジション）と数十個の Text ノードを作っていたため、
// スクロールで新しい週が現れるたびに重い合成・レイアウトが走っていた。
// v0.1 では、週の中身（帯の矩形・文字の配置・+n）を WeekRender として一度だけ計算してメモ化し、
// 描画は drawBehind 1つで行う。今日・選択日・表示月は draw の中でだけ読むので、
// それらが変わっても再コンポーズ・再レイアウトは起きず、再描画だけで済む。

private class PlacedText(val layout: TextLayoutResult, val x: Float, val y: Float)

private class BarDraw(
    val left: Float, val top: Float, val width: Float, val height: Float,
    val color: Color, val textColor: Color, val text: PlacedText,
    val roundStart: Boolean, val roundEnd: Boolean,
)

private class TimedDraw(val col: Int, val color: Color, val text: PlacedText)

private class WeekRender(
    val dates: List<LocalDate>,
    val dayNum: List<TextLayoutResult>,
    val weekNo: TextLayoutResult,
    val bars: List<BarDraw>,
    val timed: List<TimedDraw>,
    /** 列ごとの「+n」（無ければ null）。 */
    val more: List<PlacedText?>,
)

/**
 * 1行に収まる分だけを、文字（語）の境界で切って測る（T-106）。
 * softWrap=true・maxLines=1 にすると、Android の改行処理が「収まる最後の文字/語」で1行目を終え、
 * 2行目以降は描かれない。v0 の softWrap=false＋Clip は文字の途中で切れていた。
 */
private fun TextMeasurer.fitOneLine(text: String, style: TextStyle, maxWidthPx: Float): TextLayoutResult =
    measure(
        text, style, overflow = TextOverflow.Clip, softWrap = true, maxLines = 1,
        constraints = Constraints(maxWidth = maxWidthPx.toInt().coerceAtLeast(1)),
    )

private fun buildWeekRender(weekStart: LocalDate, index: EventIndex, m: GridMetrics): WeekRender {
    val layout = index.layoutWeek(weekStart)
    val measurer = m.measurer
    val px = m.px1
    val cw = m.cellW
    val cap = m.cap
    val dates = List(7) { weekStart.plusDays(it.toLong()) }

    // 列ごとの表示可能行数と隠れた件数（v0 と同じ規則：あふれたら最終行を +n に使う）
    val total = IntArray(7) { layout.firstFreeRow[it] + layout.timed[it].size }
    val visRows = IntArray(7) { if (total[it] <= cap) cap else (cap - 1).coerceAtLeast(0) }
    val visibleTimedCounts = IntArray(7) { c ->
        (visRows[c] - layout.firstFreeRow[c]).coerceIn(0, layout.timed[c].size)
    }
    val hiddenCount = IntArray(7) { c ->
        layout.bars.count { c in it.startCol..it.endCol && it.lane >= visRows[c] } +
            layout.timed[c].size - visibleTimedCounts[c]
    }

    fun rowTop(row: Int) = m.dateH + m.lineH * row

    // 帯：表示できる列ごとに区切って描く
    val bars = ArrayList<BarDraw>()
    for (seg in layout.bars) {
        var c = seg.startCol
        while (c <= seg.endCol) {
            if (seg.lane >= visRows[c]) { c++; continue }
            val runStart = c
            while (c + 1 <= seg.endCol && seg.lane < visRows[c + 1]) c++
            val runEnd = c
            val ev = seg.event
            val realStart = dates[runStart] == ev.startDate
            val realEnd = dates[runEnd] == ev.endDateInclusive
            // 日をまたぐ途中はセル境界まで描き、予定の始端と終端だけに余白と角丸を付ける。
            val left = cw * runStart + if (realStart) px else 0f
            val right = cw * (runEnd + 1) - if (realEnd) px else 0f
            val width = right - left
            val top = rowTop(seg.lane)
            val height = m.lineH - px
            val t = measurer.fitOneLine(ev.title, m.type.event, width - 5 * px)
            val color = ev.baseColor
            bars += BarDraw(
                left, top, width, height, color, textOnBar(color),
                PlacedText(t, left + 3 * px, top + (height - t.size.height) / 2f),
                realStart, realEnd,
            )
            c++
        }
    }

    // 単日の時間指定予定（時刻順・タイトルのみ）
    val timed = ArrayList<TimedDraw>()
    for (c in 0..6) {
        val firstRow = layout.firstFreeRow[c]
        for (i in 0 until visibleTimedCounts[c]) {
            val ev = layout.timed[c][i]
            val t = measurer.fitOneLine(ev.title, m.type.event, cw - 5 * px)
            timed += TimedDraw(c, ev.baseColor, PlacedText(t, cw * c + 3 * px, rowTop(firstRow + i) + (m.lineH - t.size.height) / 2f))
        }
    }

    val more = List(7) { c ->
        if (hiddenCount[c] > 0 && cap >= 1) {
            val t = measurer.fitOneLine("+${hiddenCount[c]}", m.type.annotation, cw - 5 * px)
            PlacedText(t, cw * c + 3 * px, rowTop(cap - 1) + (m.lineH - t.size.height) / 2f)
        } else null
    }

    return WeekRender(
        dates = dates,
        dayNum = dates.map { measurer.measure(it.dayOfMonth.toString(), m.type.date) },
        // ISO 週番号：その行の月曜で数える（BC2 と同じく 2026-11-01 の行 = 45）
        weekNo = measurer.measure(dates[1].get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString(), m.type.annotation),
        bars = bars, timed = timed, more = more,
    )
}

private fun DrawScope.drawWeek(
    r: WeekRender, m: GridMetrics, today: LocalDate, selected: LocalDate?, month: YearMonth,
    colors: ColorScheme, weekdays: WeekdayColors,
) {
    val px = m.px1
    val cw = m.cellW
    val backgrounds = Array(7) { c ->
        if (YearMonth.from(r.dates[c]) == month) colors.surface else colors.surfaceContainerLow
    }
    for (c in 0..6) {
        val left = cw * c
        val right = cw * (c + 1)
        val date = r.dates[c]
        val isSelected = date == selected
        val isToday = date == today
        val outside = YearMonth.from(date) != month
        drawRect(backgrounds[c], topLeft = Offset(left, 0f), size = Size(cw, size.height))
        if (c < 6) {
            val x = right - px / 2
            drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, size.height), px)
        }

        val number = r.dayNum[c]
        val numberY = (m.dateH - number.size.height) / 2
        val numberX = left + 6 * px
        if (isSelected || isToday) {
            drawRoundRect(
                color = if (isSelected) colors.primary else colors.primaryContainer,
                topLeft = Offset(numberX - 4 * px, numberY - px),
                size = Size(number.size.width + 8 * px, number.size.height + 2 * px),
                cornerRadius = CornerRadius(8 * px),
            )
        }
        val dateColor = when {
            isSelected -> colors.onPrimary
            isToday -> colors.onPrimaryContainer
            outside -> colors.onSurfaceVariant
            else -> weekdays.forColumn(c, colors.onSurface)
        }
        drawText(number, color = dateColor, topLeft = Offset(numberX, numberY))
        if (c == 0 && cw >= number.size.width + r.weekNo.size.width + 16 * px) {
            drawText(r.weekNo, color = colors.onSurfaceVariant,
                topLeft = Offset(right - r.weekNo.size.width - 4 * px, (m.dateH - r.weekNo.size.height) / 2))
        }
    }
    drawLine(colors.outlineVariant, Offset(0f, size.height - px / 2), Offset(size.width, size.height - px / 2), px)

    val endRadius = CornerRadius(3 * px)
    val barPath = Path()
    for (bar in r.bars) {
        val start = if (bar.roundStart) endRadius else CornerRadius.Zero
        val end = if (bar.roundEnd) endRadius else CornerRadius.Zero
        barPath.rewind()
        barPath.addRoundRect(RoundRect(bar.left, bar.top, bar.left + bar.width, bar.top + bar.height, start, end, end, start))
        drawPath(barPath, bar.color)
        drawText(bar.text.layout, color = bar.textColor, topLeft = Offset(bar.text.x, bar.text.y))
    }
    for (timed in r.timed) {
        drawText(timed.text.layout, color = textShade(timed.color, backgrounds[timed.col]),
            topLeft = Offset(timed.text.x, timed.text.y))
    }
    for (more in r.more) {
        if (more != null) drawText(more.layout, color = colors.onSurfaceVariant, topLeft = Offset(more.x, more.y))
    }
}

@Composable
private fun WeekRow(
    weekStart: LocalDate,
    rowH: Dp,
    metrics: GridMetrics,
    index: EventIndex,
    cache: HashMap<LocalDate, WeekRender>,
    today: () -> LocalDate,
    selected: () -> LocalDate?,
    displayMonth: () -> YearMonth,
    onDayClick: (LocalDate) -> Unit,
    colors: ColorScheme,
    weekdays: WeekdayColors,
) {
    val render = remember(weekStart, index, metrics) {
        cache.getOrPut(weekStart) { buildWeekRender(weekStart, index, metrics) }
    }
    val click by rememberUpdatedState(onDayClick)
    Box(
        Modifier
            .fillMaxWidth()
            .height(rowH)
            .pointerInput(weekStart) {
                detectTapGestures { off ->
                    val col = (off.x / (size.width / 7f)).toInt().coerceIn(0, 6)
                    click(weekStart.plusDays(col.toLong()))
                }
            }
            .drawBehind { drawWeek(render, metrics, today(), selected(), displayMonth(), colors, weekdays) }
    )
}

@Composable
private fun CalendarTabBar(tabs: List<CalendarTab>, hidden: Set<String>, onToggle: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    BoxWithConstraints(Modifier.fillMaxWidth().background(colors.surfaceContainer).navigationBarsPadding()) {
        val tabWidth = maxWidth / tabs.size.coerceIn(1, 5)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp)) {
            tabs.forEach { tab ->
                val visible = tab.calendarId !in hidden
                // DS-2: 切替は面の色の移り変わり（描画段だけ）と、色線が中央から伸びる／「非表示」が浮かぶ動きで示す。
                // 中身の差し替えは即時で、補間するのは色・横の拡大率・透明度だけ（タブの寸法は動かさない）。
                val container by animateColorAsState(
                    if (visible) colors.secondaryContainer else colors.surfaceContainer,
                    tween(Motion.Short4, easing = Motion.Standard), label = "tabContainer",
                )
                val shown = animateFloatAsState(if (visible) 1f else 0f,
                    tween(Motion.Medium1, easing = Motion.EmphasizedDecelerate), label = "tabShown")
                Column(
                    Modifier.width(tabWidth.coerceAtLeast(52.dp)).padding(horizontal = 2.dp).clip(shape)
                        .drawBehind { drawRect(container) }
                        .toggleable(value = visible, role = Role.Switch, onValueChange = { onToggle(tab.calendarId) })
                        .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (visible) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    )
                    if (visible) {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(3.dp).graphicsLayer { scaleX = shown.value }
                            .background(tab.color, CircleShape))
                    } else {
                        Text("非表示", Modifier.graphicsLayer { alpha = 1f - shown.value },
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val HM = DateTimeFormatter.ofPattern("H:mm")
private val MD = DateTimeFormatter.ofPattern("M/d")
private val MDHM = DateTimeFormatter.ofPattern("M/d H:mm")

private fun timeLabel(e: CalEvent): String = when {
    e.allDay && e.endDateInclusive == e.startDate -> "終日"
    e.allDay -> "${e.startDate.format(MD)} – ${e.endDateInclusive.format(MD)}  終日"
    e.isBar -> "${e.start!!.format(MDHM)} – ${e.end!!.format(MDHM)}"
    else -> "${e.start!!.format(HM)} – ${e.end!!.format(HM)}"
}

private val DOW_JA = mapOf(
    DayOfWeek.SUNDAY to "日", DayOfWeek.MONDAY to "月", DayOfWeek.TUESDAY to "火", DayOfWeek.WEDNESDAY to "水",
    DayOfWeek.THURSDAY to "木", DayOfWeek.FRIDAY to "金", DayOfWeek.SATURDAY to "土",
)

@Composable
private fun DayPopup(
    date: LocalDate,
    events: List<CalEvent>,
    onEvent: (CalEvent) -> Unit = {},
    onCreate: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    // DS-2: M3 のダイアログと同じく、少し縮んだ透明な状態から Emphasized Decelerate で現れ、
    // 閉じるときは Emphasized Accelerate で短く縮んで消えてから閉じる。アニメーション無効なら即時。
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(Motion.Medium2, easing = Motion.EmphasizedDecelerate)) }
    val dismiss: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(Motion.Short3, easing = Motion.EmphasizedAccelerate))
                onDismiss()
            }
        }
    }
    Dialog(onDismissRequest = dismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainerHigh,
            modifier = Modifier.graphicsLayer {
                val p = progress.value
                alpha = p
                val s = 0.9f + 0.1f * p
                scaleX = s
                scaleY = s
            },
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${date.year}年${date.monthValue}月${date.dayOfMonth}日（${DOW_JA[date.dayOfWeek]}）",
                            style = type.titleLarge, color = colors.onSurface,
                        )
                        Text("${events.size}件の予定", style = type.bodyMedium, color = colors.onSurfaceVariant)
                    }
                    // FE-1: この日で作成を始める（ポップアップは即時に閉じ、編集画面の入場を遷移として見せる）。
                    if (onCreate != null) {
                        IconButton(onClick = onCreate, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = "この日に予定を作成", tint = colors.primary)
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                if (events.isEmpty()) {
                    Text("この日に予定がありません", style = type.bodyMedium, color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
                } else {
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 440.dp)) {
                        items(events) { event ->
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) { onEvent(event) }
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                Box(Modifier.width(4.dp).fillMaxHeight().background(event.baseColor, CircleShape))
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(timeLabel(event), style = type.labelMedium, color = colors.onSurfaceVariant)
                                    Text(event.title, style = type.titleMedium, color = colors.onSurface,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (event.location.isNotEmpty()) {
                                        Text(event.location, style = type.bodyMedium, color = colors.onSurfaceVariant, maxLines = 2)
                                    }
                                    Text(event.calendarName, style = type.labelMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = dismiss, modifier = Modifier.align(Alignment.End)
                    .padding(end = 12.dp).heightIn(min = 48.dp)) { Text("閉じる") }
            }
        }
    }
}

/** 取得エラーの詳細レスポンスやアカウント情報を画面に漏らさず、次の操作を示す。 */
internal fun fetchFailureMessage(error: Throwable): String = when {
    error is SecurityException ||
        error is EventsApi.HttpError && error.code in listOf(401, 403) ||
        error is CalendarListApi.HttpError && error.code in listOf(401, 403) ->
        "読み取りの許可を確認できませんでした。再試行し、解消しない場合はサインアウトしてログインし直してください。"
    error is EventsApi.IncompleteError ->
        "予定を最後まで取得できませんでした。時間をおいて再試行してください。"
    error is EventsApi.HttpError || error is CalendarListApi.HttpError ->
        "Google カレンダーから取得できませんでした。時間をおいて再試行してください。"
    error is java.io.IOException ->
        "通信エラーで取得できませんでした。通信環境を確認して再試行してください。"
    else -> "取得できませんでした。再試行し、解消しない場合はログインし直してください。"
}

data class FetchFailureUi(
    val message: String,
    val fetchedAt: java.time.Instant?,
    val retrying: Boolean = false,
    val onRetry: () -> Unit,
)

@Composable
internal fun FetchFailureNotice(state: FetchFailureUi) {
    val colors = MaterialTheme.colorScheme
    // DS-2: 現れるときは上から透明→不透明に降りてくる（場所は即時に確保し、寸法は補間しない）。
    val entered = rememberEntranceProgress()
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).entrance(entered),
        shape = MaterialTheme.shapes.medium,
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
            Text(state.message, style = MaterialTheme.typography.titleSmall)
            Text(
                state.fetchedAt?.let {
                    val date = DateTimeFormatter.ofPattern("M/d HH:mm").withZone(ZoneId.systemDefault()).format(it)
                    "最終取得 $date の予定を表示しています。最新ではない可能性があります。"
                } ?: "予定はまだ取得できていません。",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = state.onRetry, enabled = !state.retrying, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onErrorContainer, disabledContentColor = colors.onErrorContainer,
                ),
            ) {
                BusyLabel(state.retrying, busy = "再試行中…", idle = "再試行")
            }
        }
    }
}
