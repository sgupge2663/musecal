package jp.hayashida.musecal

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Google Calendar 標準イベント色（colorId 1〜11）。 */
val GoogleEventColors: Map<String, Color> = mapOf(
    "1" to Color(0xFFA4BDFC), "2" to Color(0xFF7AE7BF), "3" to Color(0xFFDBADFF),
    "4" to Color(0xFFFF887C), "5" to Color(0xFFFBD75B), "6" to Color(0xFFFFB878),
    "7" to Color(0xFF46D6DB), "8" to Color(0xFFE1E1E1), "9" to Color(0xFF5484ED),
    "10" to Color(0xFF51B749), "11" to Color(0xFFDC2127),
)

/** FE-1: 標準11色の日本語名（Google カレンダーの表示名）。並びは Google の色選択と同じ。値は [GoogleEventColors]。 */
val GoogleEventColorNames: List<Pair<String, String>> = listOf(
    "11" to "トマト", "4" to "フラミンゴ", "6" to "ミカン", "5" to "バナナ", "2" to "セージ", "10" to "バジル",
    "7" to "ピーコック", "9" to "ブルーベリー", "1" to "ラベンダー", "3" to "グレープ", "8" to "グラファイト",
)

fun eventColorName(colorId: String?): String =
    colorId?.let { id -> GoogleEventColorNames.firstOrNull { it.first == id }?.second ?: "色 $id" } ?: "カレンダーの色"

data class CalEvent(
    val title: String,
    val allDay: Boolean,
    /** 表示上の開始日・終了日（両端含む、端末のタイムゾーン）。 */
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
    /** 時間指定のみ。 */
    val start: ZonedDateTime?,
    val end: ZonedDateTime?,
    val colorId: String?,
    /** 所属カレンダーの calendarId（V1-2）。タブの表示 ON/OFF はこの値で判定する。 */
    val calendarId: String,
    val calendarName: String,
    val calendarColor: Color,
    val location: String,
    /** Google Calendar の event id（V1-3。重複除去に使う）。同梱サンプルには無い。 */
    val eventId: String? = null,
    /**
     * events.list が timeMin/timeMax と照合するときの予定の区間 [matchStart, matchEnd)（V1-3）。表示用の日付とは別物。
     * 時間指定は start/end の時刻そのもの。終日は date を**カレンダーのタイムゾーン**の 0:00 として時刻化したもの
     * （Google の仕様「Matching all-day events to time-bracketed queries」）。同梱サンプルには無い（null）。
     */
    val matchStart: Instant? = null,
    val matchEnd: Instant? = null,
    val description: String = "",
    val recurringEventId: String? = null,
) {
    /** 終日、または日をまたぐ時間指定 → 色帯で描く。 */
    val isBar: Boolean get() = allDay || endDateInclusive > startDate

    /** 帯の色・文字色の元：colorId があればその色、無ければカレンダー色。 */
    val baseColor: Color get() = colorId?.let { GoogleEventColors[it] } ?: calendarColor
}

private fun JSONObject.str(name: String): String? =
    if (!has(name) || isNull(name)) null else getString(name).ifEmpty { null }

private fun parseHex(hex: String?, fallback: Color): Color =
    try {
        if (hex == null) fallback else Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        fallback
    }

/** 時間指定予定の表示上の終了日。0:00 ちょうどに終わる予定は前日までとみなす。 */
fun timedEndDate(zs: ZonedDateTime, ze: ZonedDateTime): LocalDate =
    if (ze.toLocalTime() == LocalTime.MIDNIGHT && ze.toLocalDate() > zs.toLocalDate())
        ze.toLocalDate().minusDays(1) else ze.toLocalDate()

/**
 * 同梱サンプル（assets/sample_events.json）を読む。V1-3 以降は本番の表示経路では使わず、
 * スクショテスト（ScreenshotTest）の fixture としてだけ使う。
 */
fun loadEvents(context: Context, zone: ZoneId = ZoneId.systemDefault()): List<CalEvent> {
    val text = context.assets.open("sample_events.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
    val arr = JSONArray(text)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val allDay = o.optBoolean("allDay", false)
        val calName = o.str("calendarName") ?: ""
        val calColor = parseHex(o.str("calendarColor"), Color(0xFF9E9E9E))
        val common = { s: LocalDate, e: LocalDate, zs: ZonedDateTime?, ze: ZonedDateTime? ->
            CalEvent(
                title = o.str("title") ?: "(無題)",
                allDay = allDay,
                startDate = s,
                endDateInclusive = if (e < s) s else e,
                start = zs, end = ze,
                colorId = o.str("colorId"),
                // サンプルには calendarId が無いので、既存タブ名から正本の calendarId を引く（V1-3 で実データに替わる）
                calendarId = o.str("calendarId") ?: knownCalendarIdForName(calName) ?: calName,
                calendarName = calName,
                calendarColor = calColor,
                location = o.str("location") ?: "",
            )
        }
        if (allDay) {
            // 終日の end は排他的（翌日）
            val s = LocalDate.parse(o.getString("start"))
            val e = LocalDate.parse(o.getString("end")).minusDays(1)
            common(s, e, null, null)
        } else {
            val zs = OffsetDateTime.parse(o.getString("start")).atZoneSameInstant(zone)
            val ze = OffsetDateTime.parse(o.getString("end")).atZoneSameInstant(zone)
            common(zs.toLocalDate(), timedEndDate(zs, ze), zs, ze)
        }
    }
}

// ---------- 色ユーティリティ ----------

fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return max(la, lb) / min(la, lb)
}

/** 帯の上の文字色：黒と白のうちコントラストの高い方。 */
fun textOnBar(bar: Color): Color =
    if (contrastRatio(Color.Black, bar) >= contrastRatio(Color.White, bar)) Color.Black else Color.White

/**
 * 文字色の予定を鮮やか・濃くする shade（仕様 §6、T-108）。
 * パレット色を HSL に変換し、色相・彩度は保ったまま明度だけを決定的に変換する。
 * 明るい背景では L' = L × 0.72（濃く）、暗い背景（選択セルの黒）では対称に L' = 1 − (1 − L) × 0.72。
 * 帯の色には適用しない（帯はパレット原色のまま）。旧 readableOn（コントラスト比に届くまで
 * 黒/白へ lerp する方式）の置き換え。
 */
fun textShade(c: Color, bg: Color): Color {
    val (h, s, l) = rgbToHsl(c.red, c.green, c.blue)
    val l2 = if (bg.luminance() > 0.4f) l * 0.72f else 1f - (1f - l) * 0.72f
    val (r, g, b) = hslToRgb(h, s, l2)
    return Color(r, g, b, c.alpha)
}

private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    val d = max - min
    if (d == 0f) return Triple(0f, 0f, l)
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    var h = when (max) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    if (h < 0f) h += 360f
    return Triple(h, s, l)
}

private fun hslToRgb(h: Float, s: Float, l: Float): Triple<Float, Float, Float> {
    val chroma = (1f - abs(2f * l - 1f)) * s
    val x = chroma * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - chroma / 2f
    val (r, g, b) = when {
        h < 60f -> Triple(chroma, x, 0f)
        h < 120f -> Triple(x, chroma, 0f)
        h < 180f -> Triple(0f, chroma, x)
        h < 240f -> Triple(0f, x, chroma)
        h < 300f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    return Triple(r + m, g + m, b + m)
}

// ---------- 週ごとのレイアウト ----------

class BarSeg(val event: CalEvent, val startCol: Int, val endCol: Int, val lane: Int)

class WeekLayout(
    val bars: List<BarSeg>,
    /** 列ごとの単日時間指定予定（時刻順）。 */
    val timed: List<List<CalEvent>>,
    /** 列ごとに、帯が使っている最下レーンの次の行番号。時間指定はここから並ぶ。 */
    val firstFreeRow: IntArray,
)

class EventIndex(events: List<CalEvent>, hiddenCalendars: Set<String> = emptySet()) {
    private val bars = ArrayList<CalEvent>()
    private val timedByDate = HashMap<LocalDate, MutableList<CalEvent>>()
    private val sortedTimedByDate = HashMap<LocalDate, List<CalEvent>>()

    init {
        for (event in events) {
            if (event.calendarId in hiddenCalendars) continue
            if (event.isBar) bars.add(event)
            else timedByDate.getOrPut(event.startDate) { ArrayList() }.add(event)
        }
    }

    // ソートは表示する週・日まで遅延し、元の表示順・帯配置を保つ。
    private fun barsBetween(start: LocalDate, end: LocalDate): List<CalEvent> =
        bars.filter { it.endDateInclusive >= start && it.startDate <= end }.sortedWith(barOrder)

    private fun timedOn(date: LocalDate): List<CalEvent> {
        val events = timedByDate[date] ?: return emptyList()
        return sortedTimedByDate.getOrPut(date) { events.sortedBy { it.start } }
    }

    /** 週レイアウトのメモ。EventIndex は表示中カレンダーの組ごとに作り直すので、無効化はそれで足りる。 */
    private val weekCache = HashMap<LocalDate, WeekLayout>()

    /** 週のレイアウト（事前計算・メモ化。スクロールで同じ週が再び現れても計算し直さない）。 */
    fun layoutWeek(weekStart: LocalDate): WeekLayout = weekCache.getOrPut(weekStart) { computeWeek(weekStart) }

    private fun computeWeek(weekStart: LocalDate): WeekLayout {
        val weekEnd = weekStart.plusDays(6)
        val occ = mutableListOf<BooleanArray>()
        val segs = mutableListOf<BarSeg>()
        for (e in barsBetween(weekStart, weekEnd)) {
            val sc = if (e.startDate < weekStart) 0 else ChronoUnit.DAYS.between(weekStart, e.startDate).toInt()
            val ec = if (e.endDateInclusive > weekEnd) 6 else ChronoUnit.DAYS.between(weekStart, e.endDateInclusive).toInt()
            var lane = occ.indexOfFirst { row -> (sc..ec).none { row[it] } }
            if (lane < 0) {
                occ.add(BooleanArray(7)); lane = occ.lastIndex
            }
            for (c in sc..ec) occ[lane][c] = true
            segs += BarSeg(e, sc, ec, lane)
        }
        val firstFree = IntArray(7) { c -> (occ.indices.lastOrNull { occ[it][c] } ?: -1) + 1 }
        val timed = List(7) { timedOn(weekStart.plusDays(it.toLong())) }
        return WeekLayout(segs, timed, firstFree)
    }

    /** 日ポップアップ用：その日にかかる予定（帯→時間指定の順）。 */
    fun eventsOn(date: LocalDate): List<CalEvent> =
        barsBetween(date, date) + timedOn(date)

    private companion object {
        val barOrder = compareBy<CalEvent> { it.startDate }
            .thenByDescending { ChronoUnit.DAYS.between(it.startDate, it.endDateInclusive) }
            .thenBy { it.start }
            .thenBy { it.title }
    }
}
