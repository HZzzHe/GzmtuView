package com.gzmtuview.ui.glass

/**
 * 周次快调触控板的手感偏好。
 *
 * [sensitivity] 为灵敏度倍数（[MIN]..[MAX]，默认 [DEFAULT]），实际步长为
 * `QuickWeekSwipeStep / sensitivity`：越高，每变更一周所需的横移距离越短。
 * 启动时读偏好，设置页滑杆写穿，触发点直接读字段，不再查盘。
 */
object WeekScrub {

    const val MIN = 0.5f
    const val MAX = 2f
    const val DEFAULT = 1f

    var sensitivity: Float = DEFAULT
        set(value) {
            field = value.coerceIn(MIN, MAX)
        }
}
