package com.gzmtuview.ui.feature

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gzmtuview.GmuApplication
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.schedule.SchedulePageCache
import com.gzmtuview.ui.settings.SettingsCard
import com.gzmtuview.ui.settings.SettingsPage
import com.gzmtuview.ui.settings.SettingsSectionTitle
import com.gzmtuview.ui.settings.SettingsToggleRow
import com.gzmtuview.ui.glass.GlassDialog
import com.gzmtuview.widget.WidgetPusher

/**
 * 「课表设置」二级页：课表与考试卡片的显示开关 + 节假日调休重排（Beta）。
 * 与设置主页同一 Miuix 设计语言（折叠顶栏 + 分组卡开关行）。
 */
@Composable
fun TimetableSettingsScreen(
    app: GmuApplication,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var loaded by remember { mutableStateOf(false) }
    var showGridLines by remember { mutableStateOf(false) }
    var showStudentName by remember { mutableStateOf(false) }
    var showTeacherName by remember { mutableStateOf(true) }
    var showExamCountdown by remember { mutableStateOf(true) }
    var holidayAdjust by remember { mutableStateOf(false) }
    // 重启确认（节假日调休需要重建界面生效）
    var confirmRestart by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showGridLines = app.store.loadShowGridLines()
        showStudentName = app.store.loadShowStudentName()
        showTeacherName = app.store.loadShowTeacherName()
        showExamCountdown = app.store.loadShowExamCountdown()
        holidayAdjust = app.store.loadHolidayAdjust()
        loaded = true
    }

    ScreenScaffold(
        hideBottomBar = true,
        overlay = {
            GlassDialog(
                visible = confirmRestart,
                onDismissRequest = { confirmRestart = false },
                title = "重启生效",
                textString = "该设置（节假日调休）需要重启软件后才会生效。",
                confirmText = "立即重启",
                onConfirm = {
                    confirmRestart = false
                    val act = ctx as? Activity
                    if (act != null) {
                        act.recreate()
                    } else {
                        Toast.makeText(ctx, "已保存，重启后生效", Toast.LENGTH_SHORT).show()
                    }
                },
                dismissText = "稍后",
                onDismiss = { confirmRestart = false },
            )
        },
    ) {
        SettingsPage(title = "课表设置", onBack = onBack) {
            Spacer(Modifier.height(8.dp))
            SettingsSectionTitle("显示")
            SettingsCard {
                SettingsToggleRow(
                    title = "课表显示课程定位辅助线",
                    subtitle = "关闭后不显示课程之间的分界线",
                    value = showGridLines,
                    loaded = loaded,
                    onChanged = {
                        showGridLines = it
                        app.store.saveShowGridLines(it)
                    },
                )
                SettingsToggleRow(
                    title = "课表显示学生姓名",
                    subtitle = "关闭后课表页仅显示周次，不显示姓名",
                    value = showStudentName,
                    loaded = loaded,
                    onChanged = {
                        showStudentName = it
                        app.store.saveShowStudentName(it)
                    },
                )
                SettingsToggleRow(
                    title = "课表显示任课老师姓名",
                    subtitle = "关闭后课表仅显示课程名称和上课地点",
                    value = showTeacherName,
                    loaded = loaded,
                    onChanged = {
                        showTeacherName = it
                        app.store.saveShowTeacherName(it)
                    },
                )
                SettingsToggleRow(
                    title = "显示考试倒计时",
                    subtitle = "关闭后考试卡片不显示剩余时间",
                    value = showExamCountdown,
                    loaded = loaded,
                    onChanged = {
                        showExamCountdown = it
                        app.store.saveShowExamCountdown(it)
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
            SettingsSectionTitle("Beta")
            SettingsCard {
                SettingsToggleRow(
                    title = "节假日调休（Beta）",
                    subtitle = "按官方放假与调休安排重排课表：放假日课程置灰，补班日显示被调走那天的课（需重启生效）",
                    value = holidayAdjust,
                    loaded = loaded,
                    onChanged = {
                        holidayAdjust = it
                        app.store.saveHolidayAdjust(it)
                        // 小部件按推送快照自行重排：立刻用页面缓存重推一次，
                        // 不必等课表页重建（用户此刻很可能停在设置页）
                        WidgetPusher.push(
                            ctx,
                            SchedulePageCache.coursesState.value,
                            SchedulePageCache.weekDatesState.value,
                            SchedulePageCache.courseColorIndexState.value,
                            app.store.loadSkippedCourses(),
                            it,
                        )
                        confirmRestart = true
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
