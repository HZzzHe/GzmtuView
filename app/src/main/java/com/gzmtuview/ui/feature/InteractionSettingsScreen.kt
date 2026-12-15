package com.gzmtuview.ui.feature

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gzmtuview.GmuApplication
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.settings.SettingsCard
import com.gzmtuview.ui.settings.SettingsPage
import com.gzmtuview.ui.settings.SettingsSectionTitle
import com.gzmtuview.ui.settings.SettingsToggleRow
import com.gzmtuview.ui.settings.settingsCardBase
import com.gzmtuview.ui.glass.Haptics
import com.gzmtuview.ui.glass.LiquidSlider
import com.gzmtuview.ui.glass.WeekScrub
import com.gzmtuview.ui.glass.WeekScrubPreview
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「交互」二级页：振动反馈与周次快调触控板手感（从「通用」拆出的独立模块）。
 * 触控板灵敏度滑杆即时写穿 [WeekScrub]，下方提供恢复默认与同款触控板预览。
 */
@Composable
fun InteractionSettingsScreen(
    app: GmuApplication,
    onBack: () -> Unit,
) {
    var loaded by remember { mutableStateOf(false) }
    var hapticFeedback by remember { mutableStateOf(false) }
    var sensitivity by remember { mutableFloatStateOf(WeekScrub.DEFAULT) }

    LaunchedEffect(Unit) {
        hapticFeedback = app.store.loadHapticFeedback()
        sensitivity = app.store.loadWeekScrubSensitivity()
        loaded = true
    }
    // 拖动即时写穿全局字段（下一手势即生效）；落盘防抖，停手 400ms 后保存一次
    LaunchedEffect(sensitivity) {
        WeekScrub.sensitivity = sensitivity
        delay(400)
        app.store.saveWeekScrubSensitivity(sensitivity)
    }

    // 滑杆折射所在分组卡片色，避免捕获层自采样
    val cardColor by rememberUpdatedState(settingsCardBase())
    val sliderBackdrop = rememberCanvasBackdrop { drawRect(cardColor) }

    ScreenScaffold(hideBottomBar = true) {
        SettingsPage(title = "交互", onBack = onBack) {
            Spacer(Modifier.height(8.dp))
            SettingsSectionTitle("振动反馈")
            SettingsCard {
                SettingsToggleRow(
                    title = "交互触感",
                    subtitle = "按钮按动、开关翻转、底部标签页切换、周次滑块跨档时给出轻微振动反馈（立即生效）",
                    value = hapticFeedback,
                    loaded = loaded,
                    onChanged = {
                        hapticFeedback = it
                        app.store.saveHapticFeedback(it)
                        // 写穿到全局触感通道：无需重启，下一次交互即生效
                        Haptics.enabled = it
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
            SettingsSectionTitle("周次快调触控板")
            SettingsCard {
                SensitivityRow(
                    value = { sensitivity },
                    backdrop = sliderBackdrop,
                    onChanged = { sensitivity = it },
                )
                BasicComponent(
                    title = "恢复默认灵敏度",
                    summary = if ((sensitivity * 10).roundToInt() == 10) {
                        "当前已是默认 ×1.0"
                    } else {
                        "当前 ×${"%.1f".format(sensitivity)} · 点按恢复默认 ×1.0"
                    },
                    onClick = { sensitivity = WeekScrub.DEFAULT },
                )
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    Text(
                        "预览：长按下方模拟底栏唤起周次快调条，按住左右拖动换周，点空白处收起" +
                            "（灵敏度、触感与线上一致）",
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                    WeekScrubPreview()
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * 灵敏度滑杆行：标题 + 动态说明 + 官方 LiquidSlider。
 * ★ value 必须是读活状态的 lambda（同设置里壁纸滑杆的拖动手感约束）。
 */
@Composable
private fun SensitivityRow(
    value: () -> Float,
    backdrop: Backdrop,
    onChanged: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            "灵敏度 ×${"%.1f".format(value())}",
            fontSize = MiuixTheme.textStyles.headline1.fontSize,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "越高，切换一周所需的滑动距离越短；越低越稳、越不易滑过头",
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(12.dp))
        LiquidSlider(
            value = value,
            onValueChange = { v ->
                // 每跨 0.1 档振一次，连续拖动不会每像素都响
                if ((v * 10).roundToInt() != (value() * 10).roundToInt()) Haptics.tick()
                onChanged(v.coerceIn(WeekScrub.MIN, WeekScrub.MAX))
            },
            valueRange = WeekScrub.MIN..WeekScrub.MAX,
            visibilityThreshold = 0.01f,
            backdrop = backdrop,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
