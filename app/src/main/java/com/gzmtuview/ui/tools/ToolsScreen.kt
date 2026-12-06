package com.gzmtuview.ui.tools

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gzmtuview.ui.PredictiveSlideOver
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.TabletUi
import com.gzmtuview.ui.settings.SettingsAccents
import com.gzmtuview.ui.settings.SettingsPage
import com.gzmtuview.ui.settings.SettingsSectionTitle
import com.gzmtuview.ui.settings.settingsCardBase
import com.gzmtuview.ui.tools.electric.ElectricFeeScreen
import com.gzmtuview.ui.tools.physical.PhysicalTestScreen
import top.yukonga.miuix.kmp.squircle.squircleSurface

/**
 * 工具箱页：工具磁贴（体测成绩计算、电费估算）。
 * 自身是 MainTabs 的 PredictiveSlideOver 覆盖页（右滑进入/跟手返回）；
 * 二级工具页共用同一套预测性返回。页面恒为实底（[SettingsPage] opaque），
 * 不显示壁纸背景效果。
 */
@Composable
fun ToolsScreen(
    onBack: () -> Unit = {},
) {
    var sub by remember { mutableStateOf<String?>(null) }
    val isWide = TabletUi.enabled.value && LocalConfiguration.current.screenWidthDp >= 600

    @Composable
    fun ToolListPage() {
        ScreenScaffold(hideBottomBar = true) {
            SettingsPage(title = "工具箱", onBack = onBack, expandable = true) {
                Spacer(Modifier.height(8.dp))
                SettingsSectionTitle("学习辅助")
                BoxWithConstraints(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    // 宽屏并排两列，窄屏单列堆叠
                    if (this.maxWidth >= 460.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ToolTile(
                                title = "体测成绩计算",
                                subtitle = "看看哪里还可以更强",
                                icon = Icons.Filled.FitnessCenter,
                                accent = SettingsAccents.Green,
                                onClick = { sub = "physical" },
                                modifier = Modifier.weight(1f),
                            )
                            ToolTile(
                                title = "电费估算",
                                subtitle = "我的电费怎么这么贵？！",
                                icon = Icons.Filled.Bolt,
                                accent = SettingsAccents.Orange,
                                onClick = { sub = "electric" },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ToolTile(
                                title = "体测成绩计算",
                                subtitle = "看看哪里还可以更强",
                                icon = Icons.Filled.FitnessCenter,
                                accent = SettingsAccents.Green,
                                onClick = { sub = "physical" },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            ToolTile(
                                title = "电费估算",
                                subtitle = "我的电费怎么这么贵？！",
                                icon = Icons.Filled.Bolt,
                                accent = SettingsAccents.Orange,
                                onClick = { sub = "electric" },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (isWide) {
        // 平板：子页原地替换（对齐 Nexio 的静态切页，不滑动）
        androidx.activity.compose.BackHandler(enabled = sub != null) { sub = null }
        when (sub) {
            "physical" -> PhysicalTestScreen(onBack = { sub = null })
            "electric" -> ElectricFeeScreen(onBack = { sub = null })
            else -> ToolListPage()
        }
    } else {
        PredictiveSlideOver(
            childKey = sub,
            onRequestClose = { sub = null },
            parent = { ToolListPage() },
            child = { key ->
                // 二级页各自持有 ScreenScaffold（电费页需要 overlay 槽挂玻璃对话框），
                // 此处不再重复包裹，避免同一 PageHost 被父子双重注册
                when (key) {
                    "physical" -> PhysicalTestScreen(onBack = { sub = null })
                    "electric" -> ElectricFeeScreen(onBack = { sub = null })
                }
            },
        )
    }
}

/**
 * 工具磁贴：叠色图标 + 标题/说明 + 展开提示。
 * 按压 0.97 缩放（graphicsLayer 纯变换，捕获层子树内安全）+ 色彩级高光。
 */
@Composable
private fun ToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "toolTilePress",
    )
    val cardColor = settingsCardBase()
    Column(
        modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(if (pressed) lerp(cardColor, scheme.onSurface, 0.05f) else cardColor)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .squircleSurface(color = accent, cornerRadius = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurface.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    null,
                    Modifier.size(15.dp),
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            subtitle,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceVariant,
        )
    }
}