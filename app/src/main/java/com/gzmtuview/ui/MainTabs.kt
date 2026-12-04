package com.gzmtuview.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.gzmtuview.ui.exams.ExamsScreen
import com.gzmtuview.ui.schedule.ScheduleScreen
import com.gzmtuview.ui.schedule.ScheduleSearchScreen
import com.gzmtuview.ui.settings.SettingsScreen
import com.gzmtuview.ui.tools.ToolsScreen

/**
 * 主界面：课表(0) / 考试(1) 两个底栏 tab + 工具箱(2，无底栏位，从课表「更多」进入)
 * + 设置/搜索覆盖页。玻璃外壳（含底栏）在此层单实例——主 tab 切换只换 [AppScreen]
 * body 里的 [AnimatedContent]，底栏/顶栏浮层恒定不重建；主 tab 间切页 =
 * 新页 96%→100% 缩放 + 淡入（从内打开）。
 *
 * 搜索是 [AppScreen] 的全屏浮层：`GlassSearchOverlay` 由 `searchOpen` 驱动原生展开/
 * 收起（胶囊从顶栏落下），不再走右侧滑入，因此再次打开能复用同一套动画；
 * 底栏由 `bottomBarSuppressed` 同步退场。
 *
 * 设置页仍是 [PredictiveSlideOver] 覆盖层（父 = 主 tab，子 = 设置）：进入右滑覆盖、
 * 系统返回手势跟手右滑出、父页视差归位——与设置内二级子页（账号/功能）、工具箱
 * 二级子页（体测/电费）共用同一套预测性返回机制。嵌套时更深的手势处理器优先，
 * 故「账号 → 设置 → 课表」逐级返回互不干扰。
 */
@Composable
fun MainTabs(
    onLogout: () -> Unit,
    onRelogin: () -> Unit = {},
    openSettingsRequest: Int = 0,
    onSettingsRequestHandled: () -> Unit = {},
) {
    // tab：底栏 0/1；2 = 工具箱（无底栏位）。settingsOpen：设置覆盖页；searchOpen：搜索浮层
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // 开屏广告摇一摇 → 直达设置页：数值自增即触发（初始 0 不动作），处理完由 AppRoot 归零
    LaunchedEffect(openSettingsRequest) {
        if (openSettingsRequest > 0) {
            searchOpen = false
            settingsOpen = true
            onSettingsRequestHandled()
        }
    }
    // 导航目标：3 = 设置覆盖页，4 = 课程搜索页；其余 = 切主 tab 并关闭覆盖页
    fun navigate(dest: Int) {
        when (dest) {
            3 -> settingsOpen = true
            4 -> searchOpen = true
            else -> {
                settingsOpen = false
                searchOpen = false
                tab = dest
            }
        }
    }
    // 主 tab（考试/工具箱）系统返回先回课表，再次返回才退出应用；
    // 设置覆盖页由 PredictiveSlideOver、搜索浮层由自身的返回处理接管，故此处禁用
    androidx.activity.compose.BackHandler(enabled = !settingsOpen && !searchOpen && tab != 0) { tab = 0 }
    AppScreen(
        selectedIndex = tab,
        onSelect = { navigate(it) },
        onSearch = { navigate(4) },
        // 搜索是原生展开的全屏浮层：底栏在它展开期间同步退场
        bottomBarSuppressed = searchOpen,
        fullScreenOverlay = {
            ScheduleSearchScreen(
                expanded = searchOpen,
                onBack = { searchOpen = false },
            )
        },
    ) {
        PredictiveSlideOver<String>(
            childKey = if (settingsOpen) "settings" else null,
            onRequestClose = { settingsOpen = false },
            parent = {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val enter = fadeIn(tween(190)) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(190, easing = LinearOutSlowInEasing),
                        )
                        (enter togetherWith fadeOut(tween(90))).apply { targetContentZIndex = 1f }
                    },
                    label = "pageSwitch",
                ) { page ->
                    when (page) {
                        0 -> ScheduleScreen(
                            onLogout = onLogout,
                            onNavigate = { navigate(it) },
                            onRelogin = onRelogin,
                        )
                        1 -> ExamsScreen(onLogout = onLogout, onNavigate = { navigate(it) })
                        2 -> ToolsScreen(
                            onLogout = onLogout,
                            onBack = { navigate(0) },
                        )
                    }
                }
            },
            child = {
                SettingsScreen(onLogout = onLogout, onNavigate = { navigate(it) })
            },
        )
    }
}
