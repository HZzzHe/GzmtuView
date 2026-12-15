package com.gzmtuview.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gzmtuview.ui.NavDests
import com.gzmtuview.ui.theme.appPageBase
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/** 触控板式滑动手感：手指横移这段距离 = 前进/后退 1 周。 */
internal val QuickWeekSwipeStep = 28.dp

/** 长按快调条的共享状态：外壳的长按直拖与条内触控板都写同一份值。 */
@Stable
internal class WeekQuickBarState {
    var value by mutableFloatStateOf(1f)
    var dragging by mutableStateOf(false)
    var interactions by mutableIntStateOf(0)
    var moved by mutableStateOf(false)
}

/**
 * 底栏长按后的周次快调条：玻璃胶囊随 [morph] 从底栏宽度拉长为长条。
 * 整条当作触控板：左右滑动按幅度（[QuickWeekSwipeStep]）调周；内部滑块只展示进度。
 * 拖动中不计时；一次滑动结束后 450ms 收起，从未交互则 4.5s 后收起。
 */
@Composable
internal fun WeekQuickBar(
    weekCount: Int,
    state: WeekQuickBarState,
    thisWeek: Int,
    morph: () -> Float,
    initialWidth: Dp,
    expandedWidth: Dp,
    bottomPadding: Dp,
    backdrop: Backdrop,
    onWeekCommit: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = morph()
    val width = initialWidth + (expandedWidth - initialWidth) * progress
    val shape = remember {
        GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))
    }
    val material = GlassNavigationBarDefaults.material()
    val isDark = isSystemInDarkTheme()
    // 进度滑块折射条自身的中性底色：不把页面课卡颜色吸进滑块
    val knobBackdrop = rememberCanvasBackdrop {
        drawRect(if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA))
    }
    // 阴影/模糊画在节点边界外：离屏层必须留出余量，否则打开时影子被裁、落层才出现
    val layerOutsets = remember {
        val reach = 26.dp
        LayerOutsets(left = reach, top = reach, right = reach, bottom = reach)
    }

    LaunchedEffect(state.dragging, state.interactions) {
        if (!state.dragging) {
            delay(if (state.interactions == 0) 4500 else 450)
            onClose()
        }
    }

    val week = state.value.roundToInt().coerceIn(1, weekCount)
    val atThisWeek = thisWeek in 1..weekCount && week == thisWeek
    Box(
        modifier
            .width(width)
            .padding(bottom = bottomPadding)
            .height(GlassNavigationBarDefaults.Height)
            .graphicsLayer {
                outsets = layerOutsets
                alpha = progress.coerceIn(0f, 1f)
            }
            .glassPanel(
                backdrop = backdrop,
                shape = shape,
                material = material,
                stroke = GlassNavigationBarDefaults.stroke(),
                shadow = GlassShadows.Float,
                shading = false,
            )
            // 触控板：整条胶囊都能横滑，滑块本身不接收手势
            .pointerInput(weekCount) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        state.dragging = true
                        state.moved = false
                    },
                    onDragEnd = {
                        state.dragging = false
                        onWeekCommit(state.value.roundToInt().coerceIn(1, weekCount))
                        if (state.moved) state.interactions++
                    },
                    onDragCancel = {
                        state.dragging = false
                        if (state.moved) state.interactions++
                    },
                ) { change, dragAmount ->
                    change.consume()
                    // 步长按灵敏度实时换算（WeekScrub 由设置页写穿）：越高每换一周越省距离
                    val stepPx = (QuickWeekSwipeStep / WeekScrub.sensitivity).toPx()
                    val prev = state.value.roundToInt()
                    state.value = (state.value + dragAmount / stepPx)
                        .coerceIn(1f, weekCount.toFloat())
                    state.moved = true
                    val next = state.value.roundToInt()
                    if (next != prev) {
                        Haptics.tick()
                        // 实时上报，课表页合并后跟着翻周
                        onWeekCommit(next)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "第 $week 周",
                Modifier.widthIn(min = 64.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                // 位于真实当前周时，周次标签标红
                color = if (atThisWeek) {
                    MiuixTheme.colorScheme.error
                } else {
                    MiuixTheme.colorScheme.onBackground
                },
                maxLines = 1,
            )
            Spacer(Modifier.width(14.dp))
            LiquidSlider(
                value = { state.value },
                onValueChange = {},
                valueRange = 1f..weekCount.toFloat(),
                visibilityThreshold = 0.01f,
                backdrop = knobBackdrop,
                interactive = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 「交互」设置页的模拟舞台：底部一条迷你 [GlassNavigationBar]（与真实底栏同材质），
 * 长按即唤起与线上同款的周次快调条——弹簧拉长、整条触控板换周、触感、自动收起全部复刻。
 *
 * 舞台内容录进捕获层供两件玻璃采样（模拟页内折射，不采整屏、不采设置卡片自身），
 * 底栏与快调条画在捕获层之外，与外壳的层序一致。
 */
@Composable
fun WeekScrubPreview(
    modifier: Modifier = Modifier,
    weekCount: Int = 20,
) {
    val stageBackdrop = rememberLayerBackdrop()
    val panelBackdrop = remember(stageBackdrop) { KyantMiuixBackdrop(stageBackdrop) }
    val state = remember { WeekQuickBarState() }
    val morph = remember { Animatable(0f) }
    var active by remember { mutableStateOf(false) }
    // 与真实底栏同口径的宽度：屏宽 42% + 动作间距 + 搜索圆钮
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    // 与外壳同一套展开/收起曲线
    LaunchedEffect(active) {
        if (active) {
            morph.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 450f))
        } else {
            morph.animateTo(0f, tween(180))
        }
    }
    // 模拟底栏的显隐动画由外层驱动（同真实底栏 AppShell）：官方组件把缩小/淡出/模糊做在
    // 自身离屏层里，层边界会把阴影裁成方框，动画结束层释放时整块阴影才出现。这里改为
    // 外层 graphicsLayer 带 outsets 把阴影一并录进层里，展开/收起时阴影随层缩放淡入不被裁。
    val barExit = remember { Animatable(0f) }
    LaunchedEffect(active) {
        barExit.animateTo(if (active) 1f else 0f, GlassMotion.navShowHide())
    }
    val barOutsets = remember {
        val reach = 26.dp
        LayerOutsets(left = reach, top = reach, right = reach, bottom = reach)
    }
    val composed = active || morph.value > 0.001f
    val mockItems = remember {
        NavDests.map { GlassNavigationItem(icon = it.icon, label = it.label) }
    }
    BoxWithConstraints(modifier.fillMaxWidth().height(176.dp)) {
        val mockBarWidth = (
            screenWidth * 0.42f + GlassNavigationBarDefaults.ActionSpacing + 54.dp
            ).coerceAtMost(maxWidth)
        val expandedWidth = (maxWidth - 32.dp).coerceAtLeast(mockBarWidth)
        // 捕获层：迷你课表页（不含任何玻璃件）
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(stageBackdrop)
                .clip(RoundedCornerShape(22.dp))
                .background(appPageBase()),
        ) {
            ScrubStageContent()
        }
        // 模拟底栏：长按触发（与外壳同一检测器；激活后同指直拖调周、事件被快调条接管）
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .pointerInput(weekCount) {
                    detectQuickWeekLongPress(
                        onActivate = {
                            Haptics.tap()
                            state.value = ThisWeekDemo.toFloat()
                            state.dragging = false
                            state.interactions = 0
                            state.moved = false
                            active = true
                        },
                        onDrag = { dx ->
                            val stepPx = (QuickWeekSwipeStep / WeekScrub.sensitivity).toPx()
                            val prev = state.value.roundToInt()
                            val next = (state.value + dx / stepPx)
                                .coerceIn(1f, weekCount.toFloat())
                            if (next != state.value) {
                                state.value = next
                                state.dragging = true
                                state.moved = true
                                if (next.roundToInt() != prev) Haptics.tick()
                            }
                        },
                        onRelease = {
                            state.dragging = false
                            if (state.moved) state.interactions++
                        },
                    )
                },
        ) {
            GlassNavigationBar(
                items = mockItems,
                selectedIndex = 0,
                onSelect = {},
                backdrop = panelBackdrop,
                defaultWindowInsetsPadding = false,
                // 入场/退场由外层驱动，避免组件内部离屏层裁掉阴影
                visible = true,
                selectedColor = MiuixTheme.colorScheme.onSurfaceContainer,
                unselectedColor = MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .width(mockBarWidth)
                    .graphicsLayer {
                        outsets = barOutsets
                        val show = 1f + (GlassMotion.NAV_HIDE_SCALE - 1f) * barExit.value
                        val visibility = ((show - GlassMotion.NAV_HIDE_SCALE) /
                            (1f - GlassMotion.NAV_HIDE_SCALE)).coerceIn(0f, 1f)
                        scaleX = show
                        scaleY = show
                        alpha = visibility
                        val blurPx =
                            ((1f - visibility) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
                        renderEffect = if (blurPx > 0.5f) {
                            BlurEffect(blurPx, blurPx, TileMode.Decal)
                        } else {
                            null
                        }
                    },
                // 与真实底栏完全同构：胶囊 + 独立搜索圆钮（预览里不接动作）
                trailingAction = {
                    GlassIconButton(
                        onClick = {},
                        backdrop = panelBackdrop,
                        size = 54.dp,
                    ) {
                        Icon(
                            Icons.Outlined.Search,
                            "搜索",
                            Modifier.size(24.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceContainer,
                        )
                    }
                },
            )
        }
        // 快调期间点舞台空白处收起（盖住已退场的模拟底栏、压在快调条之下）
        if (active) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures { active = false }
                },
            )
        }
        if (composed) {
            WeekQuickBar(
                weekCount = weekCount,
                state = state,
                thisWeek = ThisWeekDemo,
                morph = { morph.value },
                initialWidth = mockBarWidth,
                expandedWidth = expandedWidth,
                bottomPadding = 10.dp,
                backdrop = panelBackdrop,
                onWeekCommit = {},
                onClose = { active = false },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/** 预览舞台的「当前周」：落在条中段，标签标红效果也能被看到。 */
private const val ThisWeekDemo = 5

/** 舞台内容：迷你顶栏与几块课表格子，给玻璃提供可折射的层次。 */
@Composable
private fun ScrubStageContent() {
    val isDark = isSystemInDarkTheme()
    val ink = MiuixTheme.colorScheme.onBackground
    val blockAlpha = if (isDark) 0.34f else 0.85f
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .height(10.dp)
                    .width(84.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ink.copy(alpha = 0.12f)),
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.10f)),
            )
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StageBlock(Modifier.weight(1f).fillMaxSize(), Color(0xFF7FB2DD).copy(alpha = blockAlpha))
            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StageBlock(Modifier.weight(1f).fillMaxWidth(), Color(0xFF8CC7A1).copy(alpha = blockAlpha))
                StageBlock(Modifier.weight(1f).fillMaxWidth(), Color(0xFFE5B87F).copy(alpha = blockAlpha))
            }
            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StageBlock(Modifier.weight(1f).fillMaxWidth(), Color(0xFFB29DD6).copy(alpha = blockAlpha))
                StageBlock(Modifier.weight(1f).fillMaxWidth(), Color(0xFF7FB2DD).copy(alpha = blockAlpha * 0.8f))
            }
        }
        // 底部留给模拟底栏的基线空带（10dp 边距 + 54dp 条高）
        Spacer(Modifier.height(64.dp))
    }
}

@Composable
private fun StageBlock(modifier: Modifier, color: Color) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(color))
}

/**
 * 底栏长按手势：在 Initial 阶段观察、不消费；超时（且未移动/抬起）即激活。
 * 激活后同一根手指继续拖动按水平位移回调 [onDrag]，松手回调 [onRelease]；
 * 全程消费事件，避免把底栏 tab 的点击带出来。
 */
internal suspend fun PointerInputScope.detectQuickWeekLongPress(
    onActivate: () -> Unit,
    onDrag: (dx: Float) -> Unit,
    onRelease: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: return@withTimeoutOrNull
                if (!change.pressed) return@withTimeoutOrNull
                if ((change.position - down.position).getDistance() >
                    viewConfiguration.touchSlop
                ) {
                    return@withTimeoutOrNull
                }
            }
        }
        if (endedEarly == null) {
            onActivate()
            var lastX = down.position.x
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
                val dx = change.position.x - lastX
                lastX = change.position.x
                if (dx != 0f) onDrag(dx)
            }
            onRelease()
        }
    }
}