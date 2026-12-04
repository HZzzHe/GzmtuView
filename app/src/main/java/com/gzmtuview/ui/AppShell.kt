package com.gzmtuview.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.gzmtuview.ui.glass.Haptics
import com.gzmtuview.ui.wallpaper.Wallpaper
import com.gzmtuview.ui.glass.LocalAppBackdrop
import com.gzmtuview.ui.glass.KyantMiuixBackdrop
import com.gzmtuview.ui.glass.LocalMiuixBackdrop
import com.gzmtuview.ui.glass.LocalPageBackgroundBackdrop
import com.gzmtuview.ui.glass.PageBackgroundBackdrop
import com.gzmtuview.ui.glass.SyncSpinnerButton
import com.gzmtuview.ui.sync.DailySync
import com.gzmtuview.ui.sync.SyncPhase
import com.gzmtuview.ui.theme.appPageBase
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 导航项定义（底栏共用；选中/未选中同一图标）。 */
data class NavDest(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/** 底栏导航项：课表 / 考试（工具箱不再占底栏位，改从课表「更多」菜单进入）。 */
val NavDests: List<NavDest> = listOf(
    NavDest("课表", Icons.Filled.ViewTimeline, Icons.Filled.ViewTimeline),
    NavDest("考试", Icons.Filled.Assignment, Icons.Filled.Assignment),
)

/** 底栏尾部槽位：搜索圆钮 / 「同步中」模块（接力动画期间为空，让旧件先退场）。 */
private enum class BarTrailing { None, Search, Sync }

/** 尾部槽接力间隔：等前一件的退场弹簧大致落定，再让后一件入场。 */
private const val BarTrailingHandoffMs = 380L

/**
 * 页面 → 外壳的注册桥：页面通过 [ScreenScaffold] 把自己的顶栏/浮层/底栏显隐
 * 注册到这个单例上；玻璃外壳（AppScreen）在 MainTabs 层单实例持有，
 * 因此底栏/顶栏浮层不随页面切换重建——切页动画与滑块动效互不干扰。
 */
class PageHost {
    var overlay: (@Composable () -> Unit)? by mutableStateOf(null)
    var hideBottomBar: Boolean by mutableStateOf(false)
    /** 玻璃对话框显示期间临时隐藏底栏（压暗层不覆盖玻璃浮层，直接退场更干净） */
    var dialogActive: Boolean by mutableStateOf(false)
}

val LocalPageHost = staticCompositionLocalOf<PageHost> { error("PageHost not provided") }

/**
 * 为 true 时 [ScreenScaffold] 不向 [PageHost] 注册（overlay/hideBottomBar）。
 * 用于「父页常驻 + 子页浮层」的预测性返回容器：子页可见期间抑制父页注册，
 * 保证任一时刻只有子页这一个权威注册者；子页关闭后本地值翻回 false，
 * 父页 SideEffect 随之重跑并重新注册。
 */
val LocalHostSuppressed = compositionLocalOf<Boolean> { false }

/**
 * 页面级外壳：注册顶栏/浮层/底栏显隐到 [PageHost]，然后直接绘制页面内容。
 * 玻璃捕获层、底栏、顶栏浮层由上层 [AppScreen] 单实例提供。
 */
@Composable
fun ScreenScaffold(
    overlay: @Composable () -> Unit = {},
    hideBottomBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val host = LocalPageHost.current
    val suppressed = LocalHostSuppressed.current
    SideEffect {
        if (!suppressed) {
            host.overlay = overlay
            host.hideBottomBar = hideBottomBar
        }
    }
    content()
}

/**
 * 玻璃外壳（MainTabs 层单实例）：捕获层 + 顶栏浮层 + 浮层槽 + 玻璃底栏。
 * [body] 为页面切换动画与页面内容（内含各页 ScreenScaffold）。
 * 注意：drawBackdrop 的玻璃组件绝不能位于捕获层(layerBackdrop 标记的子树)内部，
 * 否则渲染树自引用 → RenderThread 栈溢出 SIGSEGV。
 */
@Composable
fun AppScreen(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit = {},
    bottomBarSuppressed: Boolean = false,
    items: List<NavDest> = NavDests,
    fullScreenOverlay: @Composable () -> Unit = {},
    body: @Composable () -> Unit,
) {
    val host = remember { PageHost() }
    val realBackdrop = rememberLayerBackdrop()
    // 二级页（hideBottomBar）也有玻璃对话框：必须恒用真实捕获层，
    // 空 backdrop 会让对话框玻璃全透明（退出登录对话框渲染异常的根因）
    val backdrop = realBackdrop
    // Miuix 组件直接采样同一份 kyant 捕获层，不重复录制页面
    val miuixBackdrop = remember(backdrop) { KyantMiuixBackdrop(backdrop) }
    // 此刻屏幕下缘画的是不是壁纸：底栏的深浅样式跟着它。
    // 未开全局背板且不在课表页时底栏背后是页面实底，必须回落到系统主题。
    val backdropIsWallpaper =
        Wallpaper.shown && (Wallpaper.global.value || selectedIndex == 0)
    // 页面内玻璃（顶栏「更多」）的采样源：底色/壁纸/压暗与背板同构，
    // 不在一棵捕获层里，玻璃材质才有真实背景可配色（深色模式不再是一块灰）。
    val scheme = MaterialTheme.colorScheme
    val bgBaseColor = rememberUpdatedState(appPageBase())
    // 程序化背板用「展示用壁纸」（预烘模糊）：与页面同一张图，模糊口径一致
    val bgWallpaper = rememberUpdatedState(
        if (backdropIsWallpaper) {
            Wallpaper.displayBitmap.value ?: Wallpaper.bitmap.value
        } else {
            null
        },
    )
    val windowSizePx = LocalWindowInfo.current.containerSize
    val pageBackgroundBackdrop = remember(windowSizePx) {
        PageBackgroundBackdrop(
            windowSizePx = windowSizePx,
            baseColor = { bgBaseColor.value },
            wallpaper = { bgWallpaper.value },
            dim = { Wallpaper.dim.value },
        )
    }

    CompositionLocalProvider(
        LocalPageHost provides host,
        LocalAppBackdrop provides backdrop,
        LocalMiuixBackdrop provides miuixBackdrop,
        LocalPageBackgroundBackdrop provides pageBackgroundBackdrop,
    ) {
        Box(Modifier.fillMaxSize()) {
            // 捕获层：页面内容。白底必须作为捕获层的【子节点】绘制——挂在
            // layerBackdrop 同一节点之前的 background 不会被记录，
            // 底栏区域透明像素会被亮度映射判为"黑"致玻璃发灰
            Box(Modifier.fillMaxSize().layerBackdrop(realBackdrop)) {
                val wp = if (backdropIsWallpaper) {
                    Wallpaper.displayBitmap.value ?: Wallpaper.bitmap.value
                } else {
                    null
                }
                // 必须是【不透明底 → 壁纸图 → 色彩级压暗遮罩】三层正常绘制：
                // 遮罩不能用 Modifier.alpha/离屏层（HyperOS 3 会丢），也不能留透明像素。
                // 壁纸模糊已在 [Wallpaper.displayBitmap] 预烘，这里不做逐帧 GPU 模糊。
                Box(Modifier.fillMaxSize().background(appPageBase()))
                if (wp != null) {
                    Image(
                        bitmap = wp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // 压暗遮罩恒为黑色：浅色下拿 surface 会变成「压白」，壁纸直接洗成白雾
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = Wallpaper.dim.value)))
                }
    // 顶栏已合并进页面 body（GlassTopBar 页内常驻），body 恒全屏：
                // 消除"独立顶部区域"，push/切页动画时顶栏跟随页面运动
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopStart,
                ) {
                    // 页面切换动画在此层内：底栏/顶栏浮层不受动画影响
                    body()
                }
            }
            // 通用玻璃浮层槽（菜单/对话框等，主窗口坐标）
            Box(Modifier.fillMaxSize()) { host.overlay?.invoke() }
            // 玻璃底栏（单实例，不随页面切换重建）：Miuix GlassNavigationBar，
            // 排版对齐 Nexio——居中「胶囊 + 间距 + 圆钮」组，单 tab 占屏 0.21，
            // 胶囊 2 tab、右侧独立搜索圆钮；玻璃直接采样页面捕获层，滚动内容可折射。
            // 工具箱不在底栏（selectedIndex 越界即整条退场），视觉上仍是全屏页。
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                val searchSize = 54.dp
                val actionGap = GlassNavigationBarDefaults.ActionSpacing
                // 尾部槽位：同步中占据搜索圆钮的位置。先让搜索退场，再让同步指示入场；
                // 同步结束反向接力，搜索重新入场。两枚圆钮同尺寸同材质，接力即原位变身。
                val syncing = DailySync.phase.value == SyncPhase.Syncing
                var trailingMode by remember { mutableStateOf(BarTrailing.Search) }
                LaunchedEffect(syncing) {
                    if (syncing) {
                        if (trailingMode != BarTrailing.Sync) {
                            trailingMode = BarTrailing.None
                            delay(BarTrailingHandoffMs)
                            trailingMode = BarTrailing.Sync
                        }
                    } else if (trailingMode == BarTrailing.Sync) {
                        trailingMode = BarTrailing.None
                        delay(BarTrailingHandoffMs)
                        trailingMode = BarTrailing.Search
                    }
                }
                val barWidth = (maxWidth * 0.42f + actionGap + searchSize).coerceAtMost(maxWidth)
                val barVisible = !host.hideBottomBar && !host.dialogActive && !bottomBarSuppressed &&
                    selectedIndex in items.indices
                // 官方组件把缩小/淡出/模糊做在整条布局的离屏层里，层边界会把阴影裁成方框，
                // 动画结束、层释放时整块阴影才出现（和对话框阴影同源）。这里由外层统一
                // 驱动动画，并给离屏层设 outsets：记录范围包含阴影（≈8dp）与模糊半径。
                val layerOutsets = remember {
                    val reach = 26.dp
                    LayerOutsets(left = reach, top = reach, right = reach, bottom = reach)
                }
                val showScale = remember {
                    Animatable(if (barVisible) 1f else GlassMotion.NAV_HIDE_SCALE)
                }
                var barInteractive by remember { mutableStateOf(barVisible) }
                LaunchedEffect(barVisible) {
                    if (barVisible) {
                        barInteractive = true
                        delay(GlassMotion.NAV_SHOW_DELAY_MS)
                        showScale.animateTo(1f, GlassMotion.navShowHide())
                    } else {
                        showScale.animateTo(GlassMotion.NAV_HIDE_SCALE, GlassMotion.navShowHide())
                        barInteractive = false
                    }
                }
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .graphicsLayer {
                            outsets = layerOutsets
                            val show = showScale.value
                            val visibility =
                                ((show - GlassMotion.NAV_HIDE_SCALE) / (1f - GlassMotion.NAV_HIDE_SCALE))
                                    .coerceIn(0f, 1f)
                            scaleX = show
                            scaleY = show
                            alpha = visibility
                            val blurPx = ((1f - visibility) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
                            renderEffect = if (blurPx > 0.5f) {
                                BlurEffect(blurPx, blurPx, TileMode.Decal)
                            } else {
                                null
                            }
                        }
                        .then(
                            if (barInteractive) {
                                Modifier
                            } else {
                                Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                                .changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            },
                        ),
                ) {
                    GlassNavigationBar(
                        items = items.map {
                            GlassNavigationItem(
                                icon = it.icon,
                                label = it.label,
                                contentDescription = it.label,
                            )
                        },
                        selectedIndex = selectedIndex,
                        onSelect = { index ->
                            if (index != selectedIndex) Haptics.tap()
                            onSelect(index)
                        },
                        backdrop = miuixBackdrop,
                        // 入场/退场由外层驱动，避免组件内部离屏层裁掉阴影
                        visible = true,
                        modifier = Modifier.width(barWidth),
                        // 图标/文字统一中性墨色（对齐 Nexio 底栏）：选中不靠颜色，
                        // 由玻璃指示器表达；未选中降一档透明度形成层次。
                        selectedColor = MiuixTheme.colorScheme.onSurfaceContainer,
                        unselectedColor = MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.6f),
                        // 尾部槽位（搜索 / 同步中）由外层状态机接力；null 期间组件自带
                        // 宽度/间距/缩放/透明度退场动画，胶囊自动补位
                        trailingAction = when (trailingMode) {
                            BarTrailing.None -> null
                            BarTrailing.Search -> {
                                {
                                    GlassIconButton(
                                        onClick = {
                                            Haptics.tap()
                                            onSearch()
                                        },
                                        backdrop = miuixBackdrop,
                                        size = searchSize,
                                    ) {
                                        Icon(
                                            Icons.Outlined.Search,
                                            "搜索",
                                            Modifier.size(24.dp),
                                            tint = MiuixTheme.colorScheme.onSurfaceContainer,
                                        )
                                    }
                                }
                            }
                            BarTrailing.Sync -> {
                                {
                                    SyncSpinnerButton(
                                        size = searchSize,
                                        tint = MiuixTheme.colorScheme.onSurfaceContainer,
                                        backdrop = miuixBackdrop,
                                    )
                                }
                            }
                        },
                    )
                }
            }
            // 全屏浮层（搜索等）：画在底栏之后，原生展开/收起时能挡住底栏
            fullScreenOverlay()
        }
    }
}
