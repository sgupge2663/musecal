package jp.hayashida.musecal

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

/**
 * EM-1: JVM スクショテスト（Roborazzi + Robolectric、エミュレータなし）。
 *
 * ベースラインは app/src/test/screenshots/ に置き git 管理する。
 * 更新は `./gradlew recordRoborazziDebug`、検証は通常の `testDebugUnitTest`
 * （check.sh / CI）でベースラインと比較され、差分があれば失敗する。
 * 手順の正本は docs/qc.md の「スクショテスト（EM-1）」節。
 *
 * 前提を固定して決定的にする:
 * - 画面サイズ・密度: w360dp-h800dp-xxhdpi（1080x2400px 相当）
 * - 「今日」: 2026-12-16（水）に固定（注入した日付から初期表示月も12月になる）
 * - タイムゾーン: Asia/Tokyo（サンプル予定の +09:00 をそのまま解釈する）
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    private var originalZone = java.util.TimeZone.getDefault()

    @org.junit.Before fun fixTimezone() {
        originalZone = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"))
    }

    @org.junit.After fun restoreTimezone() {
        java.util.TimeZone.setDefault(originalZone)
    }


    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val fixedToday = LocalDate.of(2026, 12, 16)

    private fun setAppContent(dark: Boolean = false, onCreate: (LocalDate) -> Unit = {}) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val events = loadEvents(context, ZoneId.of("Asia/Tokyo"))
        val todayState = mutableStateOf(fixedToday)
        composeRule.setContent {
            MuseCalTheme(dark = dark) {
                // V1-1 統合後のシグネチャ: サインイン済み前提の固定ダミーで描画する
                MuseCalApp(
                    events, todayState,
                    accountEmail = "screenshot@example.jp",
                    onSignOut = {},
                    onCreate = onCreate,
                    // V1-2: 実物の calendarList（2026-11-21 取得）と同じ3件を対応づけたタブ
                    tabs = mapCalendarTabs(
                        listOf(
                            CalendarListEntry("kou1995yurin530@gmail.com", "kou1995yurin530@gmail.com", backgroundColor = "#9fe1e7", primary = true),
                            CalendarListEntry("mokuyoukai.ai@gmail.com", "AI木曜会", backgroundColor = "#fad165"),
                            CalendarListEntry("ja.japanese#holiday@group.v.calendar.google.com", "日本の祝日", backgroundColor = "#9a9cff"),
                        )
                    ),
                    // V1-4a: 今すぐ同期ボタン。最終取得日時の表示も固定するため、取得済み（12/16 09:41）の状態で描く
                    sync = SyncUi(syncing = false, fetchedAt = java.time.Instant.parse("2026-12-16T00:41:00Z"), enabled = true, onSyncNow = {}),
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test fun eventEditor_failureKeepsInputAndRetries() {
        val error = mutableStateOf<String?>(null)
        val sent = mutableListOf<EventDraft>()
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(start = fixedToday.atTime(9, 0), end = fixedToday.atTime(10, 0), calendarId = "test"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    error = error.value, onCancel = {},
                    onSave = { sent += it; error.value = writeFailureMessage(java.io.IOException()) },
                )
            }
        }
        composeRule.onNodeWithText("タイトル").performTextInput("保持する予定")
        composeRule.onNodeWithText("保存").performClick()
        composeRule.onNodeWithText("保持する予定").assertIsDisplayed()
        composeRule.onNodeWithText("再試行").performClick()
        org.junit.Assert.assertEquals(2, sent.size)
        org.junit.Assert.assertEquals(sent[0], sent[1])
    }

    @Test fun eventEditor_create() = captureCreateEditor(dark = false, "event_editor_create.png")

    @Test fun eventEditor_create_dark() = captureCreateEditor(dark = true, "event_editor_create_dark.png")

    private fun captureCreateEditor(dark: Boolean, filename: String) {
        composeRule.setContent {
            MuseCalTheme(dark = dark) {
                EventEditor(
                    EventDraft(title = "打ち合わせ", start = fixedToday.atTime(9, 0),
                        end = fixedToday.atTime(10, 0), calendarId = "test",
                        location = "会議室", description = "議題を確認する"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    onCancel = {}, onSave = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/$filename"))
    }

    /** FE-1: 色は番号ではなく Google の色名と見本で選ぶ。 */
    @Test fun eventEditor_colorMenuShowsNamesAndSwatches() {
        val sent = mutableListOf<EventDraft>()
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(title = "シフト", start = fixedToday.atTime(9, 0), end = fixedToday.atTime(10, 0),
                        calendarId = "test", colorId = "4"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    onCancel = {}, onSave = { sent += it },
                )
            }
        }
        composeRule.onNodeWithText("フラミンゴ").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        listOf("カレンダーの色", "トマト", "ミカン", "バナナ", "セージ", "バジル", "ピーコック", "ブルーベリー",
            "ラベンダー", "グレープ", "グラファイト").forEach { composeRule.onNodeWithText(it).assertExists() }
        composeRule.onNode(isPopup()).captureRoboImage(File("src/test/screenshots/event_editor_color_menu.png"))
        composeRule.onNodeWithText("トマト").performClick()
        composeRule.onNodeWithText("トマト").assertIsDisplayed()
        composeRule.onNodeWithText("保存").performClick()
        assertEquals("11", sent.single().colorId)
    }

    @Test fun dayPopup_createStartsOnThatDay() {
        val created = mutableListOf<LocalDate>()
        setAppContent(onCreate = { created += it })
        openDec16InMonth()
        composeRule.onNodeWithContentDescription("この日に予定を作成").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(LocalDate.of(2026, 12, 16)), created)
        assertEquals(0, composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().size)
    }

    @Test fun headerCreate_usesSelectedDayElseToday() {
        val created = mutableListOf<LocalDate>()
        setAppContent(onCreate = { created += it })
        composeRule.onNodeWithContentDescription("予定を作成").performClick()
        openDayInMonth(column = 5) // 12/18（金）
        composeRule.onNodeWithText("閉じる").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithContentDescription("予定を作成").performClick()
        assertEquals(listOf(fixedToday, LocalDate.of(2026, 12, 18)), created)
    }

    @Test fun eventEditor_readOnlyCannotSave() {
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(title = "祝日", start = fixedToday.atStartOfDay(),
                        end = fixedToday.atStartOfDay(), allDay = true, calendarId = "test"),
                    listOf(CalendarTab("test", "祝日", androidx.compose.ui.graphics.Color.Gray)),
                    editing = true, readOnly = true, onDelete = { error("must not delete") }, onCancel = {}, onSave = { error("must not save") },
                )
            }
        }
        composeRule.onNodeWithText("予定を削除").assertDoesNotExist()
        composeRule.onNodeWithText("予定の詳細").assertIsDisplayed()
        composeRule.onNodeWithText("保存").assertIsNotEnabled()
        composeRule.onNode(hasText("祝日") and hasText("タイトル")).assertIsNotEnabled()
        composeRule.onNode(hasText("祝日") and !hasText("タイトル")).assertIsNotEnabled()
    }

    @Test fun eventEditor_deleteNeedsConfirmationAndScope() {
        val sent = mutableListOf<DeleteScope>()
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(title = "削除対象", start = fixedToday.atTime(9, 0), end = fixedToday.atTime(10, 0), calendarId = "test"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    editing = true, calendarLocked = true, onDelete = { sent += it }, onCancel = {}, onSave = {},
                )
            }
        }
        composeRule.onNodeWithText("予定を削除").performClick()
        org.junit.Assert.assertTrue(sent.isEmpty())
        composeRule.onNodeWithText("「削除対象」を削除します。削除は取り消せません。").assertIsDisplayed()
        composeRule.onNode(isDialog()).captureRoboImage(File("src/test/screenshots/event_delete_confirmation.png"))
        composeRule.onAllNodesWithText("キャンセル").onLast().performClick()
        org.junit.Assert.assertTrue(sent.isEmpty())
        composeRule.onNodeWithText("予定を削除").performClick()
        composeRule.onNodeWithText("すべての予定").performClick()
        composeRule.onNodeWithText("削除", substring = false).performClick()
        org.junit.Assert.assertEquals(listOf(DeleteScope.ALL_EVENTS), sent)
    }

    @Test fun eventEditor_recurringScope() {
        val selected = mutableStateOf(EditScope.THIS_EVENT)
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(title = "毎週の打ち合わせ", start = fixedToday.atTime(9, 0),
                        end = fixedToday.atTime(10, 0), calendarId = "test"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    editing = true, calendarLocked = selected.value == EditScope.THIS_EVENT,
                    editScope = selected.value, onEditScope = { selected.value = it },
                    onCancel = {}, onSave = {},
                )
            }
        }
        composeRule.onNodeWithText("この予定のみ").assertIsSelected()
        composeRule.onNodeWithText("すべての予定").assertIsNotSelected()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/event_editor_recurring_scope.png"))
        composeRule.onNodeWithText("タイトル").performTextReplacement("単体の入力")
        composeRule.onNodeWithText("すべての予定").performClick()
        composeRule.onNodeWithText("毎週の打ち合わせ").assertIsDisplayed()
        composeRule.onNodeWithText("単体の入力").assertDoesNotExist()
        composeRule.onNodeWithText("すべての予定").assertIsSelected()
    }

    @Test fun eventEditor_edit() {
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                EventEditor(
                    EventDraft(title = "打ち合わせ", start = fixedToday.atTime(9, 0),
                        end = fixedToday.atTime(10, 0), calendarId = "test",
                        location = "会議室", description = "議題を確認する"),
                    listOf(CalendarTab("test", "メイン", androidx.compose.ui.graphics.Color.Gray)),
                    editing = true, onDelete = {}, onCancel = {}, onSave = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/event_editor_edit.png"))
    }

    @Test
    fun initialMonth_usesInjectedToday_andDoesNotResetOnTodayChange() {
        val today = mutableStateOf(LocalDate.of(2026, 11, 22))
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                MuseCalApp(emptyList(), today, "test@example.jp", {}, emptyList())
            }
        }
        composeRule.onNodeWithText("2026年11月").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("次の月").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2026年12月").assertIsDisplayed()
        composeRule.runOnIdle {
            today.value = LocalDate.of(2027, 1, 1)
        }
        composeRule.onNodeWithText("2026年12月").assertIsDisplayed()
        composeRule.onNodeWithText("今日").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2027年1月").assertIsDisplayed()
    }

    @Test
    fun monthView_dec2026() {
        setAppContent()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/month_view.png"))
    }

    @Test
    fun monthView_dec2026_dark() {
        setAppContent(dark = true)
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/month_view_dark.png"))
        openDec16InMonth()
        composeRule.onNode(isDialog()).captureRoboImage(File("src/test/screenshots/day_popup_dec16_dark.png"))
    }

    /** EM-1 3画面目: 未ログイン案内画面（V1-1 の SignInScreen、サインイン前の初期状態）。 */
    @Test
    fun signInGuide_signedOut() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val auth = CalendarAuth(context)
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                SignInScreen(auth) {}
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/sign_in_guide.png"))
    }


    @Test
    fun signedOutRoot_hasOnlyGuide() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val auth = CalendarAuth(context)
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                MuseCalRoot(auth, androidx.compose.runtime.remember { mutableStateOf(fixedToday) })
            }
        }
        composeRule.onNodeWithText("Google でログイン").assertExists()
        composeRule.onNodeWithText("サインアウト").assertDoesNotExist()
        composeRule.onNodeWithText("今日").assertDoesNotExist()
    }

    @Test
    fun cachedStartup_showsMonthDuringAuthorization_andKeepsItOnFailure() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val email = "startup@example.test"
        context.getSharedPreferences("calendar_auth", Context.MODE_PRIVATE).edit().putString("email", email).apply()
        val tab = CalendarTab("startup", "キャッシュのカレンダー", Color.Gray)
        val week = LocalDate.of(2026, 11, 29)
        val fetchedAt = Instant.parse("2026-12-16T00:41:00Z")
        val event = CalEvent(
            "ローカルの予定", true, fixedToday, fixedToday, null, null, null,
            tab.calendarId, tab.label, tab.color, "",
        )
        EventCache(File(context.filesDir, "event-cache")).write(
            email,
            EventCache.Entry(listOf(tab), EventWindowStore.Snapshot(mapOf(week to listOf(event)), fetchedAt)),
        )
        val auth = CalendarAuth(context)
        val authorization = CompletableDeferred<CalendarAuth.CalendarAccess>()
        val requests = AtomicInteger()
        val todayState = mutableStateOf(fixedToday)
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                MuseCalRoot(auth, todayState) {
                    requests.incrementAndGet()
                    authorization.await()
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(tab.label).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("2026年12月").assertIsDisplayed()
        composeRule.onNodeWithText(tab.label).assertIsDisplayed()
        composeRule.onNodeWithText("最終取得 12/16 09:41").assertExists()
        composeRule.waitUntil(timeoutMillis = 5_000) { requests.get() > 0 }
        assertEquals(1, requests.get())

        authorization.complete(CalendarAuth.CalendarAccess.Failed(IOException()))
        composeRule.onNodeWithText("再試行").assertIsEnabled()
        composeRule.onNodeWithText(tab.label).assertIsDisplayed()
        composeRule.onNodeWithText("最終取得 12/16 09:41 の予定を表示しています。最新ではない可能性があります。").assertExists()
        openDec16InMonth()
        composeRule.onNodeWithText(event.title).assertIsDisplayed()
        assertEquals(1, requests.get())
    }

    private fun setFailure(cached: Boolean, retrying: Boolean = false, onRetry: () -> Unit = {}) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // 予定を渡しても、取得成功の記録がなければグリッドを描かない。
        val events = loadEvents(context, ZoneId.of("Asia/Tokyo"))
        composeRule.setContent {
            MuseCalTheme(dark = false) {
                MuseCalApp(
                    events, androidx.compose.runtime.remember { mutableStateOf(fixedToday) }, "screenshot@example.jp", {}, emptyList(),
                    failure = FetchFailureUi(
                        "通信エラーで取得できませんでした。通信環境を確認して再試行してください。",
                        if (cached) java.time.Instant.parse("2026-12-16T00:41:00Z") else null,
                        retrying, onRetry,
                    ),
                )
            }
        }
    }

    @Test
    fun failureWithoutCache_replacesMonth_andRetries() {
        var retries = 0
        setFailure(false) { retries++ }
        composeRule.onNodeWithText("予定はまだ取得できていません。").assertExists()
        composeRule.onAllNodes(hasScrollAction()).assertCountEquals(0)
        composeRule.onNodeWithText("再試行").performClick()
        org.junit.Assert.assertEquals(1, retries)
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/fetch_error_empty.png"))
    }

    @Test
    fun failureWithCache_keepsMonth_andWarnsOfAge() {
        setFailure(true)
        composeRule.onNodeWithText("最終取得 12/16 09:41 の予定を表示しています。最新ではない可能性があります。").assertExists()
        org.junit.Assert.assertTrue(composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("再試行").assertIsEnabled()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/fetch_error_cached.png"))
    }

    @Test
    fun retryInProgress_disablesRetry() {
        setFailure(false, true)
        composeRule.onNodeWithText("再試行中…").assertIsNotEnabled()
    }

    private fun openDec16InMonth() = openDayInMonth(column = 3)

    /** 12/13 開始の週（表示 2 行目）の [column] 列目（日曜 0）の日を開く。 */
    private fun openDayInMonth(column: Int) {
        // 月グリッド（LazyColumn）はスクロール可能なノードのうち最も背が高いもの。
        // 下部タブの横スクロールと区別するために高さで選ぶ。
        val scrollables = composeRule.onAllNodes(hasScrollAction())
        val heights = scrollables.fetchSemanticsNodes().map { it.boundsInRoot.height }
        val gridIndex = heights.indices.maxByOrNull { heights[it] } ?: error("月グリッドが見つからない")
        // 2026-12-16 は水曜（列 3）。表示週は 11/29 開始が 0 行目、12/13 開始が 2 行目。
        scrollables[gridIndex].performTouchInput {
            click(Offset(width * ((column + 0.5f) / 7f), height * (2.5f / 6f)))
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun dayPopup_dec16() {
        setAppContent()
        openDec16InMonth()
        composeRule.onNode(isDialog()).captureRoboImage(File("src/test/screenshots/day_popup_dec16.png"))
    }
}
