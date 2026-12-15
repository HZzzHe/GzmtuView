package com.gzmtuview.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.gzmtuview.GmuApplication

/**
 * 平板端 UI（Beta）开关（默认关闭）。
 *
 * 开启后宽屏设备（≥600dp）才使用平板布局：玻璃侧栏、原地切页等；
 * 关闭时保持手机式布局（底栏 + 覆盖式页面 + 预测性返回滑动）。
 * 与 [com.gzmtuview.ui.wallpaper.Wallpaper] 同构：启动读一次偏好进状态、
 * 设置页写穿，界面即时重组，无需重启。
 *
 * 2026-12-15 起 Beta 暂时下线：前端不再提供开关入口，[attach] 强制落回关闭态；
 * 此处与各处 `TabletUi.enabled` 门控原样保留，后续恢复只需把 [BETA_AVAILABLE] 改回 true
 * 并在个性化页加回开关行。
 */
object TabletUi {

    /** Beta 是否对外开放：false = 暂时下线（无前端入口、强制关闭）。 */
    private const val BETA_AVAILABLE = false

    val enabled = mutableStateOf(false)

    fun attach(ctx: Context) {
        enabled.value = BETA_AVAILABLE && GmuApplication.deps(ctx).store.loadTabletUi()
    }

    fun setEnabled(ctx: Context, value: Boolean) {
        if (!BETA_AVAILABLE) return
        GmuApplication.deps(ctx).store.saveTabletUi(value)
        enabled.value = value
    }
}
