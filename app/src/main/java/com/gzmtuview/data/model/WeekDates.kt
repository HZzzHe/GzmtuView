package com.gzmtuview.data.model

import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 学期周次-日期信息（由手机版时间表页面的第 1 周日期推导）。 */
data class WeekDates(
    val week1Monday: LocalDate,  // 第 1 周周一（开学日期）
    val weekCount: Int,          // 学期总周数（广州航海学院固定 20 周）
    val xnm: String,             // 页面所属学期（用于与用户所选学期比对）
    val xqm: String,
) {
    /** 第 [week] 周的周一。 */
    fun mondayOf(week: Int): LocalDate = week1Monday.plusDays((week - 1) * 7L)

    /** 第 [week] 周星期 [dayOfWeek]（1=周一..7=周日）的日期。 */
    fun dateOf(week: Int, dayOfWeek: Int): LocalDate =
        mondayOf(week).plusDays((dayOfWeek - 1).toLong())

    /** 日期对应的周数；不在学期内（开学前/结课后）返回第 1 周。 */
    fun weekOf(date: LocalDate): Int {
        val diff = ChronoUnit.DAYS.between(week1Monday, date)
        if (diff < 0) return 1
        val week = (diff / 7).toInt() + 1
        return if (week <= weekCount) week else 1
    }

    /** 是否属于指定学期。 */
    fun matches(semester: Semester): Boolean =
        xnm == semester.xnm && xqm == semester.xqm

    companion object {
        /** 序列化为 JSON（供缓存使用）。 */
        fun toJson(wd: WeekDates): JSONObject = JSONObject().apply {
            put("week1Monday", wd.week1Monday.toString())
            put("weekCount", wd.weekCount)
            put("xnm", wd.xnm)
            put("xqm", wd.xqm)
        }

        /** 从 JSON 还原；解析失败返回 null。 */
        fun fromJson(json: JSONObject?): WeekDates? {
            if (json == null) return null
            return try {
                WeekDates(
                    week1Monday = LocalDate.parse(json.getString("week1Monday")),
                    weekCount = json.getInt("weekCount"),
                    xnm = json.getString("xnm"),
                    xqm = json.getString("xqm"),
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

/**
 * 这次从手机版时间表页取回的日期，能不能当作 [semester] 的日期用（null 直接不可用）：
 * - 页面标注的学期一致 → 用；
 * - 页面没带学期标识（正则没抓到 xnm/xqm）且 [semester] 就是当前学期 → 按当前学期页接受；
 * - 明确标着别的学期 → 弃用（调用方回退到同学期的上一份缓存或 [fallbackWeekDates]）。
 */
fun WeekDates?.usableFor(semester: Semester, current: Semester?): WeekDates? = when {
    this == null -> null
    matches(semester) -> this
    xnm.isBlank() && xqm.isBlank() && semester == current -> this
    else -> null
}

/**
 * 内置开学日备用源（第 1 周周一）：教务手机版时间表页只给「当前学期」的周次日期。
 * 第二学期已推送到教务但课表尚为空时，完整收录/切换到的 2026-2027 第 1 学期拿不到匹配的
 * 页面日期（页面标着第 2 学期），新用户就显示不出第 1 学期的周次日期——这里直接写入已知开学日。
 * 键 = xnm to xqm（正方编码：3 = 第 1 学期，12 = 第 2 学期）。
 */
private val KnownWeek1Mondays: Map<Pair<String, String>, LocalDate> = mapOf(
    ("2026" to "3") to LocalDate.of(2026, 8, 31),  // 2026-2027 第 1 学期
    ("2026" to "12") to LocalDate.of(2027, 3, 1),  // 2026-2027 第 2 学期（备用源）
)

/** 内置开学日备用源：已知学期返回 20 周制 [WeekDates]（归属该学期；其余日期由第 1 周周一顺推），未知返回 null。 */
fun fallbackWeekDates(semester: Semester): WeekDates? =
    KnownWeek1Mondays[semester.xnm to semester.xqm]?.let { week1 ->
        WeekDates(
            week1Monday = week1,
            weekCount = 20,
            xnm = semester.xnm,
            xqm = semester.xqm,
        )
    }

/** 课表查询结果。 */
data class ScheduleResult(
    val courses: List<Course>,
    val studentName: String,
    val semesterLabel: String,
)
