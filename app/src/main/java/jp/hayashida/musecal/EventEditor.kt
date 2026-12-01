package jp.hayashida.musecal

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONObject

/** end はフォーム上では終日の最終日（API への変換時だけ翌日にする）。 */
data class EventDraft(
    val title: String = "",
    val start: LocalDateTime,
    val end: LocalDateTime,
    val allDay: Boolean = false,
    val calendarId: String,
    val colorId: String? = null,
    val location: String = "",
    val description: String = "",
) {
    fun valid(): Boolean = if (allDay) end.toLocalDate() >= start.toLocalDate() else end > start
}

/** FE-1: 新規作成の初期値。指定日（選択中の日。無ければ今日）の 9:00 から 1 時間。 */
fun newEventDraft(date: LocalDate, calendarId: String): EventDraft {
    val start = date.atTime(9, 0)
    return EventDraft(start = start, end = start.plusHours(1), calendarId = calendarId)
}

/** FE-1: 開始を変えたら、終了も同じ差分だけ動かして所要時間を保つ（BC と同じ）。 */
fun shiftEndWithStart(oldStart: LocalDateTime, oldEnd: LocalDateTime, newStart: LocalDateTime): LocalDateTime =
    oldEnd.plus(Duration.between(oldStart, newStart))

fun writableCalendars(entries: List<CalendarListEntry>): List<CalendarTab> =
    mapCalendarTabs(entries.filter { it.accessRole == "owner" || it.accessRole == "writer" })

fun createEventBody(d: EventDraft, zone: ZoneId): JSONObject {
    require(d.valid())
    fun endpoint(value: LocalDateTime, end: Boolean): JSONObject = JSONObject().apply {
        if (d.allDay) put("date", (if (end) value.toLocalDate().plusDays(1) else value.toLocalDate()).toString())
        else {
            put("dateTime", value.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            put("timeZone", zone.id)
        }
    }
    return JSONObject().apply {
        put("summary", d.title)
        put("start", endpoint(d.start, false))
        put("end", endpoint(d.end, true))
        put("location", d.location)
        put("description", d.description)
        d.colorId?.let { put("colorId", it) }
    }
}

fun CalEvent.toDraft(): EventDraft = EventDraft(
    title, start?.toLocalDateTime() ?: startDate.atStartOfDay(),
    end?.toLocalDateTime() ?: endDateInclusive.atStartOfDay(), allDay,
    calendarId, colorId, location, description,
)

fun updateEventBody(current: JSONObject, draft: EventDraft, zone: ZoneId): JSONObject {
    val result = JSONObject(current.toString())
    val edited = createEventBody(draft, zone)
    edited.keys().forEach { result.put(it, edited.get(it)) }
    if (draft.colorId == null) result.remove("colorId")
    return result
}

internal fun writeFailureMessage(error: Throwable): String =
    fetchFailureMessage(error).replace("読み取り", "書き込み").replace("から取得", "に保存").replace("取得", "保存")

internal enum class EditScope { THIS_EVENT, ALL_EVENTS }

internal fun editingEventId(event: CalEvent, scope: EditScope): String? =
    if (scope == EditScope.ALL_EVENTS) event.recurringEventId ?: event.eventId else event.eventId

internal enum class DeleteScope { THIS_EVENT, ALL_EVENTS }

/** 未確認・読み取り専用・ID不明ならAPIへ進ませない。 */
internal fun deletionEventId(event: CalEvent, writable: Boolean, confirmed: Boolean, scope: DeleteScope): String? {
    if (!writable || !confirmed || event.eventId.isNullOrBlank()) return null
    return if (scope == DeleteScope.ALL_EVENTS) event.recurringEventId ?: event.eventId else event.eventId
}

/** 作成・後続の編集で使うフォーム。通信と画面遷移は呼び出し側が持つ。 */
@Composable
internal fun EventEditor(
    initial: EventDraft,
    calendars: List<CalendarTab>,
    saving: Boolean = false,
    error: String? = null,
    editing: Boolean = false,
    readOnly: Boolean = false,
    calendarLocked: Boolean = false,
    deleteTitle: String = initial.title,
    editScope: EditScope = EditScope.THIS_EVENT,
    onEditScope: ((EditScope) -> Unit)? = null,
    editReady: Boolean = true,
    recurringDeletion: Boolean = calendarLocked,
    onDelete: ((DeleteScope) -> Unit)? = null,
    onCancel: () -> Unit,
    onSave: (EventDraft) -> Unit,
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleteScope by remember { mutableStateOf(DeleteScope.THIS_EVENT) }
    var title by rememberSaveable(initial, editScope) { mutableStateOf(initial.title) }
    var startText by rememberSaveable(initial, editScope) { mutableStateOf(initial.start.toString()) }
    var endText by rememberSaveable(initial, editScope) { mutableStateOf(initial.end.toString()) }
    var allDay by rememberSaveable(initial, editScope) { mutableStateOf(initial.allDay) }
    var calendarId by rememberSaveable(initial, editScope) { mutableStateOf(initial.calendarId) }
    var colorId by rememberSaveable(initial, editScope) { mutableStateOf(initial.colorId) }
    var location by rememberSaveable(initial, editScope) { mutableStateOf(initial.location) }
    var description by rememberSaveable(initial, editScope) { mutableStateOf(initial.description) }
    val start = LocalDateTime.parse(startText)
    val end = LocalDateTime.parse(endText)
    val draft = EventDraft(title, start, end, allDay, calendarId, colorId, location, description)
    BackHandler { if (!saving) onCancel() }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val canEdit = !saving && !readOnly
    val fields = OutlinedTextFieldDefaults.colors(
        disabledTextColor = colors.onSurface,
        disabledLabelColor = colors.onSurfaceVariant,
        disabledBorderColor = colors.outlineVariant,
    )
    Column(Modifier.fillMaxSize().background(colors.surface).navigationBarsPadding().imePadding()) {
        Surface(color = colors.surfaceContainer, contentColor = colors.onSurface) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp)) {
                Text(
                    if (readOnly) "予定の詳細" else if (editing) "予定の編集" else "予定の作成",
                    style = type.headlineSmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancel, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (readOnly) "閉じる" else "キャンセル")
                    }
                    Button(
                        onClick = { onSave(draft) },
                        enabled = canEdit && editReady && draft.valid() && calendars.any { it.calendarId == calendarId },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(disabledContentColor = colors.onSurfaceVariant),
                    ) {
                        // DS-2: 保存中は文言がクロスフェードで入れ替わり、ゆっくり明滅する。
                        BusyLabel(saving, busy = "保存中…",
                            idle = if (error != null && !error.startsWith("削除できませんでした。")) "再試行" else "保存")
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (readOnly) Text("読み取り専用の予定です。", color = colors.onSurfaceVariant, style = type.bodyMedium)
            if (error != null) {
                // DS-2: 保存・削除の失敗は、上から降りてくる入場で目に留まるようにする（場所は即時に確保）。
                val entered = rememberEntranceProgress()
                Surface(shape = MaterialTheme.shapes.medium, color = colors.errorContainer, contentColor = colors.onErrorContainer,
                    modifier = Modifier.entrance(entered)) {
                    Text(error, modifier = Modifier.fillMaxWidth().padding(12.dp), style = type.bodyMedium)
                }
            }
            if (editing && !readOnly && onEditScope != null) {
                Column(Modifier.selectableGroup()) {
                    Text("適用範囲", style = type.titleMedium)
                    ScopeOption("この予定のみ", editScope == EditScope.THIS_EVENT, !saving) { onEditScope(EditScope.THIS_EVENT) }
                    ScopeOption("すべての予定", editScope == EditScope.ALL_EVENTS, !saving) { onEditScope(EditScope.ALL_EVENTS) }
                }
            }
            if (editing && !readOnly && onDelete != null) {
                OutlinedButton(
                    onClick = { confirmingDelete = true }, enabled = !saving && editReady,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                ) { Text("予定を削除") }
            }
            OutlinedTextField(title, { title = it }, label = { Text("タイトル") }, enabled = canEdit,
                colors = fields, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("終日", style = type.titleMedium, modifier = Modifier.weight(1f))
                Switch(allDay, { allDay = it }, enabled = canEdit,
                    modifier = Modifier.semantics { contentDescription = "終日" })
            }
            DateTimeInput("開始", start, allDay, canEdit) {
                endText = shiftEndWithStart(start, end, it).toString()
                startText = it.toString()
            }
            DateTimeInput("終了", end, allDay, canEdit) { endText = it.toString() }
            if (!draft.valid()) {
                Text("終了は開始より後にしてください（終日は同日可）。", color = colors.error, style = type.bodyMedium)
            }
            HorizontalDivider()
            EditorChoice("カレンダー", calendars.firstOrNull { it.calendarId == calendarId }?.label ?: "選択してください", canEdit && !calendarLocked) { close ->
                calendars.forEach { calendar ->
                    DropdownMenuItem(text = { Text(calendar.label) }, onClick = { calendarId = calendar.calendarId; close() })
                }
            }
            if (calendars.isEmpty()) Text("書き込み可能なカレンダーがありません。", color = colors.onSurfaceVariant)
            val calendarColor = calendars.firstOrNull { it.calendarId == calendarId }?.color
            EditorChoice("色", eventColorName(colorId), canEdit,
                swatch = colorId?.let(GoogleEventColors::get) ?: calendarColor) { close ->
                DropdownMenuItem(
                    text = { Text(eventColorName(null)) },
                    leadingIcon = { EventColorSwatch(calendarColor ?: colors.outline) },
                    trailingIcon = { if (colorId == null) Text("✓") },
                    onClick = { colorId = null; close() },
                )
                GoogleEventColorNames.forEach { (id, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        leadingIcon = { EventColorSwatch(GoogleEventColors.getValue(id)) },
                        trailingIcon = { if (colorId == id) Text("✓") },
                        onClick = { colorId = id; close() },
                    )
                }
            }
            OutlinedTextField(location, { location = it }, label = { Text("場所") }, enabled = canEdit,
                colors = fields, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("説明") }, enabled = canEdit,
                minLines = 3, colors = fields, modifier = Modifier.fillMaxWidth())

        }
    }
    if (confirmingDelete && !readOnly && onDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirmingDelete = false },
            title = { Text("予定の削除") },
            text = {
                Column(Modifier.selectableGroup()) {
                    Text("「$deleteTitle」を削除します。削除は取り消せません。")
                    if (recurringDeletion) {
                        ScopeOption("この予定のみ", deleteScope == DeleteScope.THIS_EVENT, !saving) { deleteScope = DeleteScope.THIS_EVENT }
                        ScopeOption("すべての予定", deleteScope == DeleteScope.ALL_EVENTS, !saving) { deleteScope = DeleteScope.ALL_EVENTS }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { confirmingDelete = false; onDelete(deleteScope) }, enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                ) { Text("削除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }, enabled = !saving,
                    modifier = Modifier.heightIn(min = 48.dp)) { Text("キャンセル") }
            },
        )
    }

}

@Composable
private fun ScopeOption(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected, enabled, Role.RadioButton, onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(label, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun EventColorSwatch(color: Color) {
    Box(Modifier.size(20.dp).background(color, CircleShape))
}

@Composable
private fun EditorChoice(
    label: String,
    value: String,
    enabled: Boolean,
    swatch: Color? = null,
    items: @Composable (() -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                if (swatch != null) {
                    EventColorSwatch(swatch)
                    Spacer(Modifier.width(8.dp))
                }
                Text(value)
            }
            DropdownMenu(expanded, { expanded = false }) { items { expanded = false } }
        }
    }
}

@Composable
private fun DateTimeInput(label: String, value: LocalDateTime, allDay: Boolean, enabled: Boolean, onChange: (LocalDateTime) -> Unit) {
    val context = LocalContext.current
    val buttonColors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
    Column {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    DatePickerDialog(context, { _, year, month, day ->
                        onChange(value.withDayOfMonth(1).withYear(year).withMonth(month + 1).withDayOfMonth(day))
                    }, value.year, value.monthValue - 1, value.dayOfMonth).show()
                },
                enabled = enabled, colors = buttonColors,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "${label}日付" },
            ) { Text(value.toLocalDate().toString()) }
            if (!allDay) {
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(context, { _, hour, minute ->
                            onChange(value.withHour(hour).withMinute(minute))
                        }, value.hour, value.minute, true).show()
                    },
                    enabled = enabled, colors = buttonColors,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "${label}時刻" },
                ) { Text(value.format(DateTimeFormatter.ofPattern("HH:mm"))) }
            }
        }
    }
}
