package com.gzmtuview.data.cache

import com.gzmtuview.data.model.Semester
import com.gzmtuview.data.model.WeekDates
import com.gzmtuview.data.model.fallbackWeekDates
import com.gzmtuview.data.net.ZFClient
import com.gzmtuview.data.pref.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 「当前实际上课学期」判定：期末/开学前教务手机端可能已经切到下一学期，但上一学期
 * 还没结课（甚至手机端时间表页的周次日期也已属于下一学期）。按各学期的起止区间判断
 * 今天落在哪个学期内，而不是盲信教务列表第一项。
 *
 * 区间数据源优先级：
 * 1. 校历起止（手机端校历查询页 ksrq/jsrq，带 xnm/xqm 可查任意学期，本地缓存）；
 * 2. 该学期周次日期缓存（它曾是当前学期时手机端时间表页给的开学日 + 20 周）；
 * 3. 内置开学日备用源（已知学年，如 2026-2027 两学期）。
 * 都判不出（寒暑假空档 / 没有任何日期信息）返回 null，由调用方回退教务当前学期。
 */
suspend fun semesterRange(
    store: SettingsStore,
    cache: ScheduleCache,
    sem: Semester,
): Pair<LocalDate, LocalDate>? = withContext(Dispatchers.IO) {
    store.loadSemesterTerm(sem, allowStale = true)?.let { return@withContext it.start to it.end }
    val wd = cache.load(sem)?.weekDates ?: fallbackWeekDates(sem) ?: return@withContext null
    wd.week1Monday to wd.week1Monday.plusDays(wd.weekCount * 7L - 1)
}

/** 在按时间倒序的学期列表里找包含今天的学期（区间不重叠，取第一个命中）。 */
suspend fun resolveActiveSemester(
    store: SettingsStore,
    cache: ScheduleCache,
    semesters: List<Semester>,
    today: LocalDate = LocalDate.now(),
): Semester? = withContext(Dispatchers.IO) {
    for (sem in semesters) {
        val (start, end) = semesterRange(store, cache, sem) ?: continue
        if (!today.isBefore(start) && !today.isAfter(end)) return@withContext sem
    }
    null
}

/**
 * 补校历起止：只查列表里最近两个缺失或已过 TTL（30 天）的学期，失败静默——
 * 离线/接口异常时仍由过期旧值、周次缓存与内置备用源兜底。
 */
suspend fun ensureSemesterTerms(store: SettingsStore, client: ZFClient, semesters: List<Semester>) =
    withContext(Dispatchers.IO) {
        for (sem in semesters.take(2)) {
            if (store.loadSemesterTerm(sem) != null) continue
            val term = runCatching { client.fetchSemesterTerm(sem) }.getOrNull() ?: continue
            runCatching { store.saveSemesterTerm(sem, term) }
        }
    }

/** 同学期备用周次日期：内置备用源 → 校历起止推导（任意学年可用，固定 20 周制）。 */
suspend fun weekDatesFallback(store: SettingsStore, sem: Semester): WeekDates? =
    withContext(Dispatchers.IO) {
        fallbackWeekDates(sem)?.let { return@withContext it }
        val term = store.loadSemesterTerm(sem, allowStale = true) ?: return@withContext null
        WeekDates(term.start, 20, sem.xnm, sem.xqm)
    }
