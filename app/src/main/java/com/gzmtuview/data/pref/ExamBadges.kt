package com.gzmtuview.data.pref

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 底栏「考试」红点的待读状态。
 *
 * 数据层在 [com.gzmtuview.data.cache.ScheduleCache] 落盘考试/成绩时与
 * 上一份缓存比对：出现新课程 → 对应模块标红；进入考试页看到对应 Tab 即销账。
 * 状态会持久化，冷启动 [restore] 后依旧有效。
 */
object ExamBadges {

    var newExams by mutableStateOf(false)
        private set
    var newGrades by mutableStateOf(false)
        private set

    /** 底栏红点是否显示（任一模块有待读新增）。 */
    val hasAny: Boolean get() = newExams || newGrades

    private var persist: ((Boolean, Boolean) -> Unit)? = null

    /** 挂持久化通道（启动时由 Application 注入一次）。 */
    fun attach(persist: (Boolean, Boolean) -> Unit) {
        this.persist = persist
    }

    /** 冷启动恢复待读状态；不写盘。 */
    fun restore(exams: Boolean, grades: Boolean) {
        newExams = exams
        newGrades = grades
    }

    fun markNewExams() {
        if (newExams) return
        newExams = true
        persist?.invoke(newExams, newGrades)
    }

    fun markNewGrades() {
        if (newGrades) return
        newGrades = true
        persist?.invoke(newExams, newGrades)
    }

    fun clearExams() {
        if (!newExams) return
        newExams = false
        persist?.invoke(newExams, newGrades)
    }

    fun clearGrades() {
        if (!newGrades) return
        newGrades = false
        persist?.invoke(newExams, newGrades)
    }
}
