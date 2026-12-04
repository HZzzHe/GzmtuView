package com.gzmtuview.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.gzmtuview.ui.glass.KyantMiuixBackdrop
import com.gzmtuview.ui.glass.LayeredBackdrop
import com.gzmtuview.ui.glass.PageBackgroundBackdrop
import com.gzmtuview.ui.wallpaper.Wallpaper
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton as MiuixGlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置族页面统一外壳：折叠大标题玻璃顶栏 + 渐进模糊带 + 内容捕获层。
 * 主页 [expandable] = true（大标题随滚动折叠）；二级页 false（常驻折叠栏）。
 *
 * 配色不走 Miuix 的 surface/surfaceContainer 语义：本应用的 Miuix 映射沿用
 * 旧 Flutter 色板（surface 近白、surfaceContainer 浅灰蓝，已全面中性化），明暗关系与 Miuix 默认
 * （页面灰、卡片白）相反，直接照搬会得到「白底灰卡」。这里固定用设置族色板：
 * 浅色 = 灰底 + 近白卡片，深色 = 主题 surface + 让位壁纸。
 */
@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    expandable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pageBase = settingsPageBase()
    var headerPx by remember { mutableIntStateOf(0) }
    val headerTopPad = with(LocalDensity.current) { headerPx.toDp() }
    val contentBackdrop = rememberLayerBackdrop()
    val bgBaseColor = rememberUpdatedState(pageBase)
    // 设置族是滑入覆盖页：SlideOverShell 不透明，页内透不出壁纸；顶带若采样壁纸
    // 就会在页顶拉出一条亮壁纸带（与下方页面底色断层）。这里顶层只采样页面底色。
    val windowSizePx = LocalWindowInfo.current.containerSize
    val pageBackground = remember(windowSizePx) {
        PageBackgroundBackdrop(
            windowSizePx = windowSizePx,
            baseColor = { bgBaseColor.value },
            wallpaper = { null },
            dim = { Wallpaper.dim.value },
        )
    }
    val barBackdrop = remember(pageBackground, contentBackdrop) {
        KyantMiuixBackdrop(LayeredBackdrop(pageBackground, contentBackdrop))
    }
    val bandColor = pageBase
    val bandBrush = remember(bandColor) {
        GlassTopAppBarDefaults.bandBrush(bandColor.copy(alpha = 0.30f))
    }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blurBandHeight = statusBarTop + TopAppBarDefaults.CollapsedHeight + 10.dp
    val blurGradient = remember(blurBandHeight) {
        ProgressiveBlur.Top.copy(curve = 0.6f)
    }
    val blurColors = remember(bandColor) {
        BlurColors(
            blendColors = listOf(
                BlendColorEntry(bandColor.copy(alpha = 0.20f), BlurBlendMode.SrcOver),
            ),
        )
    }
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()

    Box(Modifier.fillMaxSize().background(settingsPageBaseResolved())) {
        Column(
            Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scrollState)
                .padding(top = headerTopPad)
                .padding(bottom = 40.dp),
            content = content,
        )
        // 只采样内容、不含顶栏自身；画在顶栏之下、列表之上
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(blurBandHeight)
                .progressiveTextureBlur(
                    backdrop = barBackdrop,
                    shape = RectangleShape,
                    blurRadius = 12f,
                    gradient = blurGradient,
                    colors = blurColors,
                ),
        )
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { headerPx = it.height },
        ) {
            GlassTopAppBar(
                title = title,
                largeTitle = title,
                expandable = expandable,
                backdrop = barBackdrop,
                scrollBehavior = scrollBehavior,
                bandBrush = bandBrush,
                navigationIcon = {
                    MiuixGlassIconButton(
                        onClick = onBack,
                        inheritTopBarMaterial = false,
                        backdrop = barBackdrop,
                    ) {
                        Icon(
                            MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                            "返回",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        }
    }
}

/** 设置分组卡：近白（浅色）/ 一档浮起（深色），不走 Miuix surfaceContainer 映射。 */
@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.defaultColors(
            color = settingsCardBase(),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        content = content,
    )
}

/** 小节标题：左缘对齐卡片行的图标列（页边距 16 + 卡片内边距 16）。 */
@Composable
internal fun SettingsSectionTitle(text: String) {
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(start = 32.dp, top = 8.dp, bottom = 8.dp),
    )
}

/** 设置入口图标底色（叠色底板）：固定色板，不随深浅模式变化。 */
internal object SettingsAccents {
    val Blue = Color(0xFF3482FF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Orange = Color(0xFFFF8A00)
    val Gray = Color(0xFF8E8E8E)
}

/** 叠色图标：色块底板 + 白色字形（参考 Nexio 设置页入口图标）。 */
@Composable
internal fun SettingsEntryIcon(icon: ImageVector, accent: Color) {
    Box(
        Modifier
            .size(28.dp)
            .squircleSurface(color = accent, cornerRadius = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
    }
}

/** 设置分组行：Miuix BasicComponent 形态（叠色图标 + 标题/说明 + 右箭头）。 */
@Composable
internal fun SettingsMiuixRow(
    title: String,
    summary: String,
    icon: ImageVector,
    accent: Color,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    BasicComponent(
        title = title,
        summary = summary,
        startAction = { SettingsEntryIcon(icon, accent) },
        endActions = if (showChevron) {
            {
                Icon(
                    Icons.Outlined.ChevronRight,
                    null,
                    Modifier.size(17.dp),
                    tint = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
        } else {
            null
        },
        onClick = onClick,
    )
}