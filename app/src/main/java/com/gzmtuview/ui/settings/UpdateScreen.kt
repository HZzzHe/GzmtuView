package com.gzmtuview.ui.settings

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gzmtuview.data.net.ReleaseInfo
import com.gzmtuview.data.net.UpdateService
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.glass.DynamicGradientBackground
import com.gzmtuview.ui.glass.GlassActionButton
import com.gzmtuview.ui.update.UpdateCenter
import com.gzmtuview.ui.update.formatNotes
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults

/** 检查更新页的品牌蓝：与桌面图标底色一致。 */
private val BrandBlue = Color(0xFF3A8DCC)

/** 卡片内嵌白框：外沿距卡边 10dp、线宽 3dp（与旧 border 口径一致）。 */
private val HeroFrameInset = 10.dp
private val HeroFrameStroke = 3.dp

/** 灯塔画布尺寸与落位：底座探入白框描边 1dp，直接立在白框上。 */
private val LighthouseWidth = 160.dp
private val LighthouseHeight = 144.dp
private val LighthouseEndPadding = 6.dp
private val LighthouseBottomPadding = 12.dp

/** 灯塔基座半宽占画布宽的比例（Lighthouse 绘制与白框固定不透明区共用此口径）。 */
private const val LighthouseBaseHalfWidthRatio = 0.198f

/**
 * 平板端卡片的尺寸限值：与手机端卡片同一口径（约 360×640dp、宽高比 0.5625），
 * 不再随右栏宽度拉长——卡片渲染规模（ASCII 字符场/流光背景/海面）因此有上界，避免卡顿。
 */
private const val HeroCardAspect = 0.5625f
private val HeroCardMaxWidth = 360.dp
private val HeroCardMaxHeight = 640.dp

/** 平板分屏右栏里更新日志列的最小可用宽度：卡片在此前提下尽量贴近手机端大小。 */
private val NotesColumnMinWidth = 160.dp

/** 平板竖屏（更新日志移到卡片下方）时给日志卡预留的最小高度。 */
private val PortraitNotesMinHeight = 180.dp

/** 灯室灯窗中心在灯塔画布高度中的位置（射灯发射点）。 */
private const val LanternYRatio = 0.255f

/**
 * 灯塔射灯：硬直光锥（无羽化），随机摆扫方向与光锥大小。
 * 角度相对竖直向上（向左为正）；光锥半张角随机范围覆盖整组字标与 VIEW 条。
 */
private const val BeamAngleMinDeg = -10f
private const val BeamAngleMaxDeg = 38f
private const val BeamStartAngleDeg = 14f
private const val BeamHalfAngleMinDeg = 7f
private const val BeamHalfAngleMaxDeg = 14f
/** 光锥亮度（白色不透明度，开灯满亮时峰值）。 */
private const val BeamOpacity = 0.12f
private const val BeamOpenMs = 1600
/** 关灯：光锥收拢 + 亮度渐暗；重新亮起：亮度渐起 + 光锥张开到新随机大小。 */
private const val BeamOffMs = 680
private const val BeamOnFadeMs = 300
private const val BeamReopenMs = 560

/** 字标锁排：左边距 26dp、满宽 GZMTU 墨迹、VIEW 白条占内容宽 56%、条高 34dp。 */
private val LockupPadX = 26.dp
private val LockupWordmarkTop = 45.dp
private val LockupBarGap = 30.dp
private const val LockupBarWidthFraction = 0.56f
private val LockupBarHeight = 34.dp
private val LockupBarTextStart = 14.dp
private val LockupBarTextGap = 8.dp

/** ASCII 字符场口径（沿用登录页 BrandLockup）：3.4dp 单元、密度字形表、白色墨。 */
private const val AsciiCellDp = 3.4f
private const val AsciiHeavyGlyphs = "#@*#*@"
private const val AsciiMidGlyphs = "#+=*o"
private const val AsciiLightGlyphs = "=o:."
private const val AsciiWordmarkInkAlpha = 0.85f
private const val AsciiBarUnderlay = 0.34f
private const val AsciiBarInkAlpha = 0.78f

/**
 * 「更新」二级页：直角品牌蓝主卡（内嵌白描边、满宽 GZMTU 字标、直角 VIEW 白条、
 * 当前版本、天空海鸥与光照、右下角灯塔与占卡高 1/2 的 ASCII 海面）。
 * 手机端整页不可滚动：卡片按「顶栏以下页面」的 4/5 定高、余下 1/5 放玻璃按钮，
 * 卡片区可左右滑动在「更新卡片 / 更新日志」两页间切换；
 * 平板分屏右栏：横屏为双栏（左侧主卡维持手机端大小与宽高比上限，右侧更新日志与主卡齐高，
 * 下方通栏检查按钮）；竖屏更新日志移到卡片下方常驻，主卡吃满右栏、最大放大到 1:1 正方形。
 * 检查过程与结果仍由全局 UpdateDialogHost 统一呈现。
 */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val checking = UpdateCenter.checking
    // 平板分屏右栏（嵌入式设置详情）：左卡右日志
    val embedded = LocalSettingsEmbedded.current
    // 更新日志数据（手机端滑动页与平板右栏共用）：进页静默拉一次最新 Release
    val currentVersion = remember(ctx) { UpdateCenter.installedVersion(ctx) }
    LaunchedEffect(Unit) { UpdateCenter.loadLatest(ctx) }
    // 卡片高度 ≈ 顶栏以下页面的 4/5，余下 1/5 留给按钮区
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageH = (screenH - statusBarTop - TopAppBarDefaults.CollapsedHeight - navBottom)
        .coerceAtLeast(420.dp)
    // 再扣卡片上方 8dp 呼吸距后，按 4:1 分给主卡与按钮区，整页恰好落在导航栏之上
    val contentH = (pageH - 8.dp).coerceAtLeast(400.dp)
    val cardH = contentH * 0.8f
    val buttonZoneH = contentH * 0.2f
    ScreenScaffold(hideBottomBar = true) {
        SettingsPage(title = "更新", onBack = onBack, scrollable = false) {
            if (embedded) {
                UpdateTabletPane(checking = checking)
            } else {
                Spacer(Modifier.height(8.dp))
                // 手机端：左滑看更新日志、右滑回更新卡片（两页常驻组合，切回卡片不重放开灯）
                val pagerState = rememberPagerState(pageCount = { 2 })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().height(cardH),
                    beyondViewportPageCount = 1,
                ) { page ->
                    when (page) {
                        0 -> UpdateHeroCard(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                        )
                        else -> UpdateNotesCard(
                            latest = UpdateCenter.latest,
                            loading = UpdateCenter.latestLoading,
                            currentVersion = currentVersion,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(buttonZoneH),
                    contentAlignment = Alignment.Center,
                ) {
                    // 与登录页同一套液态玻璃 CTA、同宽同高
                    GlassActionButton(
                        label = if (checking) "检查中…" else "检查更新",
                        onClick = { UpdateCenter.check(ctx, manual = true) },
                        enabled = !checking,
                        loading = checking,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * 平板分屏右栏布局：
 * - 横屏：左侧主卡受手机端限值（高不超过 [HeroCardMaxHeight]、宽不超过 [HeroCardMaxWidth]、
 *   按 0.5625 宽高比定宽；先给更新日志列留 [NotesColumnMinWidth]），右侧更新日志卡与主卡齐高，
 *   下方是通栏的检查更新按钮。
 * - 竖屏：更新日志卡移到主卡下方常驻显示；主卡放大上限为一比一（宽 = 高），
 *   宽度吃满右栏，高度不超过宽度（日志卡至少留 [PortraitNotesMinHeight]，不够高时正方形缩小）。
 */
@Composable
private fun ColumnScope.UpdateTabletPane(checking: Boolean) {
    val ctx = LocalContext.current
    val currentVersion = remember(ctx) { UpdateCenter.installedVersion(ctx) }
    val latest = UpdateCenter.latest
    val loadingLatest = UpdateCenter.latestLoading
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val padStart = 20.dp
        val padEnd = 16.dp
        val topGap = 8.dp
        val bottomGap = 16.dp
        val gap = 14.dp
        val buttonH = 52.dp
        val buttonGap = 14.dp
        val availH = (maxHeight - topGap - bottomGap).coerceAtLeast(1.dp)
        if (landscape) {
            val availW = (maxWidth - padStart - padEnd - gap).coerceAtLeast(1.dp)
            // 手机端限值：卡片高不超过 HeroCardMaxHeight、宽不超过 HeroCardMaxWidth，宽高比锁定；
            // 先给更新日志列留出最小可用宽度，卡片吃掉剩余宽度，尽量贴近手机端大小；
            // 日志卡与卡片齐高且下方还要放按钮，因此卡片高度还要给按钮行留出空间
            val columnMaxH = (availH - buttonH - buttonGap).coerceAtLeast(1.dp)
            val cardH = minOf(columnMaxH, HeroCardMaxHeight)
            val cardW = minOf(
                HeroCardMaxWidth,
                cardH * HeroCardAspect,
                availW - NotesColumnMinWidth,
            ).coerceAtLeast(120.dp)
            val finalCardH = cardW / HeroCardAspect
            Row(
                Modifier.fillMaxSize().padding(start = padStart, end = padEnd),
            ) {
                UpdateHeroCard(
                    Modifier
                        .padding(top = topGap)
                        .width(cardW)
                        .height(finalCardH),
                )
                Spacer(Modifier.width(gap))
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = topGap, bottom = bottomGap),
                ) {
                    // 更新日志卡与主卡齐高（同顶同底）
                    UpdateNotesCard(
                        latest = latest,
                        loading = loadingLatest,
                        currentVersion = currentVersion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(finalCardH),
                    )
                    Spacer(Modifier.height(buttonGap))
                    GlassActionButton(
                        label = if (checking) "检查中…" else "检查更新",
                        onClick = { UpdateCenter.check(ctx, manual = true) },
                        enabled = !checking,
                        loading = checking,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            val availW = (maxWidth - padStart - padEnd).coerceAtLeast(1.dp)
            val maxCardH = (availH - gap - buttonGap - buttonH - PortraitNotesMinHeight)
                .coerceAtLeast(1.dp)
            // 竖屏卡片放大上限为一比一：宽 = 高 = min(右栏可用宽, 给日志与按钮留够后的可用高)
            val side = minOf(availW, maxCardH)
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = padStart, end = padEnd, top = topGap, bottom = bottomGap),
            ) {
                // 竖屏：卡片失去右侧日志列后吃满右栏，最大放大到 1:1 正方形
                UpdateHeroCard(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(side)
                        .height(side),
                )
                Spacer(Modifier.height(gap))
                // 更新日志模块移到卡片下方常驻显示
                UpdateNotesCard(
                    latest = latest,
                    loading = loadingLatest,
                    currentVersion = currentVersion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Spacer(Modifier.height(buttonGap))
                GlassActionButton(
                    label = if (checking) "检查中…" else "检查更新",
                    onClick = { UpdateCenter.check(ctx, manual = true) },
                    enabled = !checking,
                    loading = checking,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 平板右栏更新日志卡：标题 + 版本摘要 + 可滚动的更新说明（与检查更新对话框同一份整形文本）。 */
@Composable
private fun UpdateNotesCard(
    latest: ReleaseInfo?,
    loading: Boolean,
    currentVersion: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        colors = CardDefaults.defaultColors(
            color = settingsCardBase(),
            contentColor = scheme.onSurface,
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Text(
                "更新日志",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                if (latest != null) {
                    "当前版本 $currentVersion · 最新版本 ${latest.tagName}"
                } else {
                    "当前版本 $currentVersion"
                },
                fontSize = 12.sp,
                color = scheme.onSurface.copy(alpha = 0.55f),
            )
            if (latest != null && UpdateService.isNewer(latest.tagName, currentVersion)) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(scheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        "发现新版本 ${latest.tagName}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = scheme.onSurface.copy(alpha = 0.08f))
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    latest != null -> Text(
                        formatNotes(latest.notes),
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = scheme.onSurface.copy(alpha = 0.78f),
                    )
                    loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "正在获取最新更新日志…",
                            fontSize = 13.sp,
                            color = scheme.onSurface.copy(alpha = 0.6f),
                        )
                    }
                    else -> Text(
                        "暂无法获取更新日志，点击下方「检查更新」重试。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = scheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

/**
 * 直角品牌蓝主卡：流动不透明度的嵌入白框、左上满宽字标与直角 VIEW 白条、
 * 天空海鸥与光照、右下角 Lighthouse（塔基直接立在白框上）与占卡高 1/2 的 ASCII 海面。
 */
@Composable
private fun UpdateHeroCard(modifier: Modifier = Modifier) {
    // 海面、海鸥共用同一相位，周期循环无缝衔接
    val transition = rememberInfiniteTransition(label = "heroSea")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "seaPhase",
    )
    // 射灯状态：当前方向（度）、光锥半张角（度）、亮度（0 = 关灯）
    val beamAngle = remember { Animatable(BeamStartAngleDeg) }
    val beamHalf = remember { Animatable(0f) }
    val beamGlow = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val rnd = Random(System.nanoTime())
        fun randomAngle(): Float =
            BeamAngleMinDeg + rnd.nextFloat() * (BeamAngleMaxDeg - BeamAngleMinDeg)
        fun randomHalf(): Float =
            BeamHalfAngleMinDeg + rnd.nextFloat() * (BeamHalfAngleMaxDeg - BeamHalfAngleMinDeg)
        // 进页缓缓开灯：光锥从 0 张开到随机大小，同时亮度渐起
        launch { beamGlow.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
        beamHalf.animateTo(randomHalf(), tween(BeamOpenMs, easing = FastOutSlowInEasing))
        // 张开后稍停片刻再开始摆扫
        delay(rnd.nextLong(900L, 1700L))
        // 随机摆扫：每次随机新方向与新光锥大小，缓入缓出慢速转过去
        var lastAngle = beamAngle.value
        // 关灯契机：每完成一轮摆扫后，且距上次关灯至少隔了完整一轮，才随机小憩关灯
        var swingsSinceOff = 0
        while (true) {
            var targetAngle = randomAngle()
            var tries = 0
            while (abs(targetAngle - lastAngle) < 14f && tries++ < 8) targetAngle = randomAngle()
            val targetHalf = randomHalf()
            val swingMs = (6800L + rnd.nextLong(2800L)).toInt()
            coroutineScope {
                launch { beamHalf.animateTo(targetHalf, tween(swingMs, easing = FastOutSlowInEasing)) }
                beamAngle.animateTo(targetAngle, tween(swingMs, easing = FastOutSlowInEasing))
            }
            lastAngle = targetAngle
            if (swingsSinceOff >= 1 && rnd.nextFloat() < 0.5f) {
                // 关灯动画：光锥缓缓收拢、亮度柔和渐暗（不是硬切），字标随光锥收窄渐次退回实体
                coroutineScope {
                    launch { beamGlow.animateTo(0f, tween(BeamOffMs, easing = FastOutSlowInEasing)) }
                    beamHalf.animateTo(0f, tween(BeamOffMs, easing = FastOutSlowInEasing))
                }
                // 熄灭小憩片刻，再缓缓重新亮起（光锥张开到新的随机大小）
                delay(rnd.nextLong(550L, 1300L))
                val reopenHalf = randomHalf()
                coroutineScope {
                    launch {
                        beamGlow.animateTo(1f, tween(BeamOnFadeMs, easing = FastOutSlowInEasing))
                    }
                    beamHalf.animateTo(reopenHalf, tween(BeamReopenMs, easing = FastOutSlowInEasing))
                }
                swingsSinceOff = 0
                delay(rnd.nextLong(450L, 1200L))
            } else {
                swingsSinceOff++
                delay(rnd.nextLong(450L, 1600L))
            }
        }
    }
    val beamAngleRad = beamAngle.value * (PI.toFloat() / 180f)
    val beamHalfRad = beamHalf.value * (PI.toFloat() / 180f)
    val beamGlowValue = beamGlow.value
    BoxWithConstraints(modifier) {
        // 卡片背景：登录页同款动态流光（深蓝光点在品牌蓝底上漂移）
        DynamicGradientBackground(
            isDark = true,
            surface = BrandBlue,
            modifier = Modifier.fillMaxSize(),
        )
        // 光照：右上方的柔和天光 + 左中部的微弱反光
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.14f),
                    radius = size.width * 0.72f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(size.width * 0.25f, size.height * 0.62f),
                    radius = size.width * 0.5f,
                ),
            )
        }
        // 海面：占卡高约 1/2 的 ASCII 波浪带（先画，灯塔直接立在白框上）
        AsciiSea(
            phase = t,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight * 0.5f),
        )
        // 天空海鸥：缓慢漂移、轻扇翅膀（贴在海面线以上的天空区域）
        Gulls(
            phase = t,
            modifier = Modifier.fillMaxSize(),
        )
        // 灯塔射灯：硬直光锥（无羽化，在灯塔剪影之下、海面海鸥之上）
        LighthouseBeam(
            angleRad = beamAngleRad,
            halfRad = beamHalfRad,
            alpha = BeamOpacity * beamGlowValue,
            modifier = Modifier.fillMaxSize(),
        )
        // 灯塔：底座略探入嵌入的白色描边下沿，白底相融，看上去直接立在白框上
        Lighthouse(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = LighthouseEndPadding, bottom = LighthouseBottomPadding)
                .size(width = LighthouseWidth, height = LighthouseHeight),
        )
        // 字标与版本：实体锁排与登录页同款 ASCII 字符场按射灯光锥实时切换
        HeroLockup(
            beamAngleRad = beamAngleRad,
            beamHalfRad = beamHalfRad,
            beamOn = beamGlowValue > 0.01f,
            modifier = Modifier.fillMaxSize(),
        )
        // 嵌入的白色描边：不透明度沿框流动（像卡片背景的流光），灯塔底座所在的
        // 底框一段固定不透明并向两侧羽化过渡（最后画，海面不压线）
        FlowingFrame(
            phase = t,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * 流动不透明度的嵌入白框：3dp 白色描边沿周长分区缓慢起伏（双频行波，整数倍频保证
 * 绕框首尾无缝），灯塔底座落点附近固定不透明并向外羽化过渡回流动值。
 * 优先 AGSL RuntimeShader 单次绘制；设备不支持时退回恒亮白框。
 */
private const val HeroFrameShader = """
uniform float2 size;
uniform float inset;
uniform float halfStroke;
uniform float phase;
uniform float2 fixedPoint;
uniform float fixedRadius;
uniform float feather;
layout(color) uniform half4 color;

half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 p = coord - c;
    float2 he = c - vec2(inset);
    // 直角矩形环的切比雪夫距离：|d| <= halfStroke 即描边带（直角斜接）
    float d = max(abs(p.x) - he.x, abs(p.y) - he.y);
    float cover = clamp(halfStroke - abs(d) + 0.5, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0, 0.0, 0.0, 0.0);

    // 周长进度 u：上→右→下→左顺时针
    float w = 2.0 * he.x;
    float h = 2.0 * he.y;
    float dt = p.y + he.y;
    float dr = he.x - p.x;
    float db = he.y - p.y;
    float dl = p.x + he.x;
    float s;
    if (dt <= dr && dt <= db && dt <= dl) {
        s = p.x + he.x;
    } else if (dr <= db && dr <= dl) {
        s = w + (p.y + he.y);
    } else if (db <= dl) {
        s = w + h + (he.x - p.x);
    } else {
        s = 2.0 * w + h + (he.y - p.y);
    }
    float u = s / (2.0 * (w + h));

    float flow = 0.89
        + 0.10 * sin(6.2831853 * (2.0 * u) - phase)
        + 0.055 * sin(6.2831853 * (5.0 * u) + 2.0 * phase + 1.7);
    flow = clamp(flow, 0.76, 1.0);

    // 灯塔底座落点周围固定不透明，外圈 smoothstep 羽化
    float dist = distance(coord, fixedPoint);
    float fixedMask = 1.0 - smoothstep(fixedRadius, fixedRadius + feather, dist);
    float alpha = mix(flow, 1.0, fixedMask) * cover;
    return color * alpha;
}
"""

@Composable
private fun FlowingFrame(phase: Float, modifier: Modifier = Modifier) {
    val shader = remember {
        if (isRuntimeShaderSupported()) RuntimeShader(HeroFrameShader) else null
    }
    Canvas(modifier) {
        val insetPx = (HeroFrameInset + HeroFrameStroke * 0.5f).toPx()
        val halfStrokePx = (HeroFrameStroke * 0.5f).toPx()
        if (shader != null) {
            shader.apply {
                setFloatUniform("size", size.width, size.height)
                setFloatUniform("inset", insetPx)
                setFloatUniform("halfStroke", halfStrokePx)
                setFloatUniform("phase", phase)
                setFloatUniform(
                    "fixedPoint",
                    size.width - (LighthouseEndPadding + LighthouseWidth * 0.5f).toPx(),
                    size.height - insetPx,
                )
                setFloatUniform(
                    "fixedRadius",
                    LighthouseWidth.toPx() * LighthouseBaseHalfWidthRatio + 8.dp.toPx(),
                )
                setFloatUniform("feather", 28.dp.toPx())
                setColorUniform("color", Color.White)
            }
            drawRect(ShaderBrush(shader.asComposeShader()))
        } else {
            drawRect(
                color = Color.White.copy(alpha = 0.95f),
                topLeft = Offset(insetPx, insetPx),
                size = Size(size.width - insetPx * 2f, size.height - insetPx * 2f),
                style = Stroke(width = halfStrokePx * 2f),
            )
        }
    }
}

/** 射灯发射点：灯塔画布内灯室灯窗中心（卡片坐标 px），光束与字标切换共用同一口径。 */
private fun Density.beamOrigin(width: Float, height: Float): Offset = Offset(
    width - (LighthouseEndPadding + LighthouseWidth * 0.5f).toPx(),
    height - (LighthouseBottomPadding + LighthouseHeight * (1f - LanternYRatio)).toPx(),
)

/** 硬直光锥：灯室出发、两条直边、均匀不透明度的实心楔形（无羽化）。 */
@Composable
private fun LighthouseBeam(
    angleRad: Float,
    halfRad: Float,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        if (alpha <= 0.001f || halfRad <= 0.002f) return@Canvas
        val origin = beamOrigin(size.width, size.height)
        val far = hypot(size.width, size.height) * 1.35f
        val wedge = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(
                origin.x + far * (-sin(angleRad + halfRad)),
                origin.y + far * (-cos(angleRad + halfRad)),
            )
            lineTo(
                origin.x + far * (-sin(angleRad - halfRad)),
                origin.y + far * (-cos(angleRad - halfRad)),
            )
            close()
        }
        // Canvas 默认不裁剪越界绘制：光锥必须裁在卡片范围内，不能照到卡外页面/顶栏
        clipRect {
            drawPath(wedge, Color.White.copy(alpha = alpha))
        }
    }
}

/** 密度字符单元格（移植自登录页 AsciiBrand：位置、倾角、风摆相位、入场延迟与字形池）。 */
private class AsciiCell(
    val x: Float,
    val y: Float,
    val angle: Float,
    val phase: Float,
    val appearAt: Float,
    val jitterX: Float,
    val jitterY: Float,
    val poolIndex: Int,
    var glyph: Char,
)

private class AsciiArt(val cells: Array<AsciiCell>)

private class BarTextRun(
    val text: String,
    val x: Float,
    val baseline: Float,
    val typeface: Typeface,
    val sizePx: Float,
    val letterSpacing: Float,
    val drawPaint: Paint,
)

private class HeroLockupArt(
    val padX: Float,
    val wordmarkTop: Float,
    val wordmarkMask: Bitmap?,
    val wordmarkArt: AsciiArt?,
    val barLeft: Float,
    val barTop: Float,
    val barW: Int,
    val barH: Int,
    val barMask: Bitmap?,
    val barArt: AsciiArt?,
    val barRuns: List<BarTextRun>,
    val barFillPaint: Paint,
    val cells: Array<AsciiCell>,
)

/** 系统默认字族按字重取字形（API < 28 退回粗/常规两档）。 */
private fun systemTypeface(weight: Int, fallbackStyle: Int): Typeface =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
        runCatching { Typeface.create(Typeface.DEFAULT, weight, false) }.getOrDefault(Typeface.DEFAULT)
    } else {
        Typeface.create(Typeface.DEFAULT, fallbackStyle)
    }

/** 用 MiSans 同口径的重字形把词光栅化成满宽掩码（实体绘制与 ASCII 采样共用）。 */
private fun buildHeroWordMask(word: String, widthPx: Float, typeface: Typeface): Bitmap? {
    val probe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 200f
        letterSpacing = -0.01f
    }
    val bounds = Rect()
    probe.getTextBounds(word, 0, word.length, bounds)
    if (bounds.width() <= 0) return null
    probe.textSize = 200f * widthPx / bounds.width()
    probe.getTextBounds(word, 0, word.length, bounds)
    val bmpW = max(ceil(widthPx).toInt(), 1)
    val bmpH = max(ceil(bounds.height().toFloat()).toInt(), 1)
    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    AndroidCanvas(bmp).drawText(word, -bounds.left.toFloat(), -bounds.top.toFloat(), probe)
    return bmp
}

/** 从掩码位图采样出 ASCII 网格（与登录页 buildArt 同算法：词标按覆盖率平滑分档，长条只留实心）。 */
private fun buildAsciiArt(mask: Bitmap, cellPx: Float, seed: Int, wordMode: Boolean): AsciiArt? {
    val bmpW = mask.width
    val bmpH = mask.height
    if (bmpW <= 0 || bmpH <= 0) return null
    val alpha = IntArray(bmpW * bmpH)
    mask.getPixels(alpha, 0, bmpW, 0, 0, bmpW, bmpH)
    val cols = ceil(bmpW / cellPx).toInt()
    val rows = max(ceil(bmpH / cellPx).toInt(), 1)
    val cells = ArrayList<AsciiCell>((cols * rows) * 2 / 3)
    val rnd = Random(seed)
    for (row in 0 until rows) {
        for (col in 0 until cols) {
            val x0 = (col * cellPx).toInt()
            val y0 = (row * cellPx).toInt()
            val x1 = minOf((x0 + cellPx).toInt(), bmpW - 1)
            val y1 = minOf((y0 + cellPx).toInt(), bmpH - 1)
            if (x1 <= x0 || y1 <= y0) continue
            var sum = 0L
            var n = 0
            var yy = y0
            while (yy < y1) {
                var xx = x0
                while (xx < x1) {
                    sum += (alpha[yy * bmpW + xx] ushr 24)
                    n++
                    xx += 2
                }
                yy += 2
            }
            if (n == 0) continue
            val coverage = sum / n / 255f
            if (wordMode) {
                if (coverage < 0.42f) continue
            } else {
                if (coverage < 0.86f) continue
            }
            val cx = (col + 0.5f) * cellPx
            val cy = (row + 0.5f) * cellPx
            val angle = 0.14f * sin(cx * 0.045f + cy * 0.07f) +
                0.07f * sin(cx * 0.013f - cy * 0.021f + 2.1f)
            val poolIndex = if (wordMode) {
                val tuft = 0.6f * sin(cx * 0.031f + cy * 0.043f) +
                    0.4f * sin(cx * 0.011f - cy * 0.017f + 1.7f)
                when {
                    coverage < 0.59f -> 2
                    tuft > 0.1f -> 0
                    else -> 1
                }
            } else {
                if (coverage >= 0.95f) 0 else 1
            }
            val pool = when (poolIndex) {
                0 -> AsciiHeavyGlyphs
                1 -> AsciiMidGlyphs
                else -> AsciiLightGlyphs
            }
            cells += AsciiCell(
                x = cx,
                y = cy,
                angle = angle,
                phase = cx * 0.02f + cy * 0.03f + rnd.nextFloat() * 0.35f,
                appearAt = (col.toFloat() / cols) * 420f + rnd.nextFloat() * 200f,
                jitterX = (rnd.nextFloat() - 0.5f) * cellPx * 0.12f,
                jitterY = (rnd.nextFloat() - 0.5f) * cellPx * 0.12f,
                poolIndex = poolIndex,
                glyph = pool[rnd.nextInt(pool.length)],
            )
        }
    }
    return AsciiArt(cells.toTypedArray())
}

/** VIEW 白条掩码：实心白条上按实体文字位置镂空出「VIEW | 版本」，供 ASCII 长条采样。 */
private fun buildHeroBarMask(barW: Int, barH: Int, runs: List<BarTextRun>): Bitmap? {
    if (barW <= 0 || barH <= 0) return null
    val bmp = Bitmap.createBitmap(barW, barH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)
    for (run in runs) {
        val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = run.typeface
            textSize = run.sizePx
            letterSpacing = run.letterSpacing
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawText(run.text, run.x, run.baseline, clear)
    }
    return bmp
}

private fun buildHeroLockupArt(density: Density, widthPx: Float, cellPx: Float): HeroLockupArt {
    val padX = with(density) { LockupPadX.toPx() }
    val contentW = (widthPx - padX * 2f).coerceAtLeast(1f)
    val heavy = systemTypeface(900, Typeface.BOLD)
    val bold = systemTypeface(700, Typeface.BOLD)
    val semibold = systemTypeface(600, Typeface.BOLD)
    val wordMask = buildHeroWordMask("GZMTU", contentW, heavy)
    val wordmarkTop = with(density) { LockupWordmarkTop.toPx() }
    val wordmarkH = wordMask?.height?.toFloat() ?: with(density) { LockupBarHeight.toPx() }
    val barLeft = padX
    val barTop = wordmarkTop + wordmarkH + with(density) { LockupBarGap.toPx() }
    val barW = (contentW * LockupBarWidthFraction).toInt().coerceAtLeast(1)
    val barH = with(density) { LockupBarHeight.toPx() }.toInt().coerceAtLeast(1)

    val gap = with(density) { LockupBarTextGap.toPx() }
    var cursor = with(density) { LockupBarTextStart.toPx() }
    val viewSize = with(density) { 22.sp.toPx() }
    val viewSpacing = with(density) { 4.sp.toPx() } / viewSize
    val sepSize = with(density) { 15.sp.toPx() }
    val verSize = with(density) { 14.sp.toPx() }
    val runs = ArrayList<BarTextRun>(3)
    fun addRun(text: String, typeface: Typeface, sizePx: Float, letterSpacing: Float, color: Color) {
        val probe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = sizePx
            this.letterSpacing = letterSpacing
        }
        val width = probe.measureText(text)
        val fm = probe.fontMetrics
        val baseline = barH / 2f - (fm.ascent + fm.descent) / 2f
        val drawPaint = Paint(probe).apply { this.color = color.toArgb() }
        runs += BarTextRun(text, cursor, baseline, typeface, sizePx, letterSpacing, drawPaint)
        cursor += width + gap
    }
    addRun("VIEW", bold, viewSize, viewSpacing, BrandBlue)
    addRun("|", Typeface.DEFAULT, sepSize, 0f, BrandBlue.copy(alpha = 0.35f))
    addRun(kAppVersion, semibold, verSize, 0f, BrandBlue.copy(alpha = 0.85f))

    val barMask = buildHeroBarMask(barW, barH, runs)
    val wordArt = wordMask?.let {
        buildAsciiArt(it, cellPx, "GZMTU".hashCode() * 31 + contentW.toInt(), wordMode = true)
    }
    val barArt = barMask?.let { buildAsciiArt(it, cellPx, barH * 31 + 7, wordMode = false) }
    val cells = (wordArt?.cells ?: emptyArray()) + (barArt?.cells ?: emptyArray())
    return HeroLockupArt(
        padX = padX,
        wordmarkTop = wordmarkTop,
        wordmarkMask = wordMask,
        wordmarkArt = wordArt,
        barLeft = barLeft,
        barTop = barTop,
        barW = barW,
        barH = barH,
        barMask = barMask,
        barArt = barArt,
        barRuns = runs,
        barFillPaint = Paint().apply { color = android.graphics.Color.WHITE },
        cells = cells,
    )
}

private fun drawSolidLockup(nc: AndroidCanvas, art: HeroLockupArt, maskTint: Paint) {
    art.wordmarkMask?.let {
        maskTint.alpha = 255
        nc.drawBitmap(it, art.padX, art.wordmarkTop, maskTint)
    }
    nc.drawRect(art.barLeft, art.barTop, art.barLeft + art.barW, art.barTop + art.barH, art.barFillPaint)
    for (run in art.barRuns) {
        nc.drawText(run.text, art.barLeft + run.x, art.barTop + run.baseline, run.drawPaint)
    }
}

private fun drawAsciiLockup(
    nc: AndroidCanvas,
    art: HeroLockupArt,
    elapsedMs: Float,
    cellPx: Float,
    inkPaint: Paint,
    fm: Paint.FontMetrics,
    maskTint: Paint,
) {
    val t = elapsedMs / 1000f
    val gust = 0.55f + 0.45f * sin(t * 0.42f + 1.1f)
    val one = CharArray(1)
    fun drawCells(cells: Array<AsciiCell>, ox: Float, oy: Float, inkAlpha: Float) {
        for (c in cells) {
            val a = ((elapsedMs - c.appearAt) / 180f).coerceIn(0f, 1f)
            if (a <= 0f) continue
            val sway = (c.angle + 0.09f * gust * sin(t * 1.15f + c.phase * 6.28f)) *
                (180f / PI.toFloat())
            val bob = cellPx * 0.07f * sin(t * 0.9f + c.phase * 6.28f + 1.3f)
            nc.save()
            nc.translate(ox + c.x + c.jitterX, oy + c.y + c.jitterY + bob)
            nc.rotate(sway)
            inkPaint.alpha = (a * inkAlpha * 255f).toInt()
            one[0] = c.glyph
            nc.drawText(one, 0, 1, 0f, -(fm.ascent + fm.descent) / 2f, inkPaint)
            nc.restore()
        }
    }
    art.wordmarkArt?.let { drawCells(it.cells, art.padX, art.wordmarkTop, AsciiWordmarkInkAlpha) }
    art.barMask?.let {
        maskTint.alpha = ((elapsedMs / 320f).coerceIn(0f, 1f) * AsciiBarUnderlay * 255f).toInt()
        nc.drawBitmap(it, art.barLeft, art.barTop, maskTint)
    }
    art.barArt?.let { drawCells(it.cells, art.barLeft, art.barTop, AsciiBarInkAlpha) }
}

/**
 * 字标锁排：射灯光锥外以实体白字/白条呈现，光锥照射区域内切换为登录页同款 ASCII 字符场
 * （GZMTU 密度字符 + VIEW 镂空长条；字符随风轻摆并偶尔换字）。实体与字符场共用同一份
 * 掩码与版面坐标，切换边界严丝合缝；光锥路径与 [LighthouseBeam] 同参。
 */
@Composable
private fun HeroLockup(
    beamAngleRad: Float,
    beamHalfRad: Float,
    beamOn: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val ctx = LocalContext.current
    val glyphTypeface = remember(ctx) {
        runCatching {
            Typeface.Builder(ctx.assets, "fonts/MiSansLatinVF.ttf")
                .setFontVariationSettings("'wght' 700")
                .build()
        }.getOrDefault(Typeface.DEFAULT)
    }
    BoxWithConstraints(modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val cellPx = with(density) { AsciiCellDp.dp.toPx() }
        val art = remember(widthPx, density, cellPx) { buildHeroLockupArt(density, widthPx, cellPx) }
        var time by remember(art) { mutableFloatStateOf(0f) }
        val inkPaint = remember(cellPx, glyphTypeface) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = glyphTypeface
                textSize = cellPx * 1.3f
                textAlign = Paint.Align.CENTER
                color = android.graphics.Color.WHITE
            }
        }
        val fm = remember(inkPaint) { inkPaint.fontMetrics }
        val maskTint = remember {
            Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(android.graphics.Color.WHITE, PorterDuff.Mode.SRC_IN)
            }
        }
        LaunchedEffect(art) {
            if (art.cells.isEmpty()) return@LaunchedEffect
            val rnd = Random(7)
            while (true) {
                delay(75L)
                time += 0.075f
                repeat(2) {
                    val cell = art.cells[rnd.nextInt(art.cells.size)]
                    val pool = when (cell.poolIndex) {
                        0 -> AsciiHeavyGlyphs
                        1 -> AsciiMidGlyphs
                        else -> AsciiLightGlyphs
                    }
                    cell.glyph = pool[rnd.nextInt(pool.length)]
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val elapsedMs = time * 1000f
            val lit = beamOn && beamHalfRad > 0.002f
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                if (!lit) {
                    // 关灯 / 光锥未张开：全部实体锁排
                    drawSolidLockup(nc, art, maskTint)
                    return@drawIntoCanvas
                }
                val origin = beamOrigin(size.width, size.height)
                val far = hypot(size.width, size.height) * 1.35f
                val beamWedge = Path().apply {
                    moveTo(origin.x, origin.y)
                    lineTo(
                        origin.x + far * (-sin(beamAngleRad + beamHalfRad)),
                        origin.y + far * (-cos(beamAngleRad + beamHalfRad)),
                    )
                    lineTo(
                        origin.x + far * (-sin(beamAngleRad - beamHalfRad)),
                        origin.y + far * (-cos(beamAngleRad - beamHalfRad)),
                    )
                    close()
                }.asAndroidPath()
                // 光锥外：实体锁排
                nc.save()
                nc.clipOutPath(beamWedge)
                drawSolidLockup(nc, art, maskTint)
                nc.restore()
                // 硬直光锥内：登录页同款 ASCII 字符场（与光锥边界同一条硬边）
                nc.save()
                nc.clipPath(beamWedge)
                drawAsciiLockup(nc, art, elapsedMs, cellPx, inkPaint, fm, maskTint)
                nc.restore()
            }
        }
    }
}

/**
 * ASCII 海面：密度字形随相位漂移起伏。
 * 只用首尾可无缝衔接的整数倍频正弦，周期循环不跳变；字形预先排版，逐帧只摆位置。
 */
@Composable
private fun AsciiSea(phase: Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val glyphs = remember(measurer) {
        val style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold)
        listOf("~", "-", ".", "_").associateWith { measurer.measure(AnnotatedString(it), style) }
    }
    Canvas(modifier) {
        // 漂移/起伏会把边缘字形甩出画布：裁到卡片范围内，避免海面溢出到卡片外
        clipRect {
            val glyphW = 13.dp.toPx()
            val rowH = 15.dp.toPx()
            val cols = (size.width / glyphW).toInt() + 2
            val rows = (size.height / rowH).toInt().coerceAtLeast(1)
            for (row in 0 until rows) {
                val baseY = size.height - (rows - row) * rowH
                // 海面扩到半幅后行数翻倍：按行位置归一化透明度，整体由浅到深的梯度与原先一致
                val alpha = 0.07f + 0.30f * (row + 1f) / rows
                for (col in 0 until cols) {
                    val wave = sin(2f * phase + col * 0.8f + row * 1.3f)
                    val ch = when {
                        wave > 0.45f -> "~"
                        wave > -0.1f -> "-"
                        wave > -0.6f -> "."
                        else -> null
                    } ?: continue
                    val drift = sin(phase + col * 0.55f + row * 0.9f) * glyphW * 0.22f
                    val bob = sin(phase + col * 0.7f) * 2.5.dp.toPx()
                    drawText(
                        textLayoutResult = glyphs.getValue(ch),
                        color = Color.White.copy(alpha = alpha),
                        topLeft = Offset(col * glyphW + drift, baseY + bob),
                    )
                }
            }
        }
    }
}

/** 天空海鸥：三只翼弧小鸥，随相位漂移、轻扇翅膀（坐标按整卡比例，落在海面线以上的天空）。 */
@Composable
private fun Gulls(phase: Float, modifier: Modifier) {
    Canvas(modifier) {
        gull(
            cx = size.width * 0.30f + sin(phase + 0.8f) * 10.dp.toPx(),
            cy = size.height * 0.44f + sin(2f * phase + 1.9f) * 3.dp.toPx(),
            span = 8.dp.toPx(),
            flap = sin(2f * phase + 0.8f),
            alpha = 0.72f,
        )
        gull(
            // 机位在 VIEW 白条右缘之外的天空：1:1 竖屏卡片上白条占到 0.55W，0.62W 仍留出翅尖余量
            cx = size.width * 0.62f + sin(phase + 2.3f) * 8.dp.toPx(),
            cy = size.height * 0.385f + sin(2f * phase + 4.1f) * 2.5.dp.toPx(),
            span = 6.dp.toPx(),
            flap = sin(2f * phase + 2.3f),
            alpha = 0.58f,
        )
        gull(
            cx = size.width * 0.70f + sin(phase + 4.6f) * 9.dp.toPx(),
            cy = size.height * 0.475f + sin(2f * phase + 0.4f) * 2.dp.toPx(),
            span = 5.dp.toPx(),
            flap = sin(2f * phase + 4.6f),
            alpha = 0.5f,
        )
    }
}

/** 一只海鸥：两段上拱的翼弧，翼尖高度随 [flap] 起伏。 */
private fun DrawScope.gull(cx: Float, cy: Float, span: Float, flap: Float, alpha: Float) {
    val tipDip = span * (0.30f + 0.22f * flap)
    val color = Color.White.copy(alpha = alpha)
    val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
    drawPath(
        Path().apply {
            moveTo(cx - span, cy + tipDip)
            quadraticTo(cx - span * 0.45f, cy - span * 0.30f, cx, cy)
        },
        color,
        style = stroke,
    )
    drawPath(
        Path().apply {
            moveTo(cx, cy)
            quadraticTo(cx + span * 0.45f, cy - span * 0.30f, cx + span, cy + tipDip)
        },
        color,
        style = stroke,
    )
}

/**
 * 右下角的灯塔：全直线切面构成（尖锥屋顶、菱形顶饰、直角瞭望台与两级直角基座），
 * 白色塔身 + 蓝色环带/灯窗（借底色镂空）。
 * 不画岸边岩石与浪线：基座下沿与画布底边齐平，画布压在嵌入的白色描边内缘上，
 * 白色基座与白框融为一体——灯塔直接立在白框上。
 */
@Composable
private fun Lighthouse(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = 0.50f * w
        val white = Color.White

        // 顶饰：细尖针 + 菱形尖（不用圆球，保持利落）
        drawRect(
            white,
            topLeft = Offset(cx - 0.007f * w, 0.05f * h),
            size = Size(0.014f * w, 0.075f * h),
        )
        drawPath(
            Path().apply {
                moveTo(cx, 0.012f * h)
                lineTo(cx + 0.026f * w, 0.05f * h)
                lineTo(cx, 0.085f * h)
                lineTo(cx - 0.026f * w, 0.05f * h)
                close()
            },
            white,
        )

        // 尖锥屋顶：直边三角（取代圆弧拱顶）
        drawPath(
            Path().apply {
                moveTo(cx - 0.105f * w, 0.198f * h)
                lineTo(cx, 0.088f * h)
                lineTo(cx + 0.105f * w, 0.198f * h)
                close()
            },
            white,
        )

        // 灯室：白色矩形房间 + 镂空双格灯窗（白色中梃）
        drawRect(
            white,
            topLeft = Offset(cx - 0.064f * w, 0.192f * h),
            size = Size(0.128f * w, 0.118f * h),
        )
        drawRect(
            BrandBlue,
            topLeft = Offset(cx - 0.044f * w, 0.222f * h),
            size = Size(0.088f * w, 0.056f * h),
        )
        drawRect(
            white,
            topLeft = Offset(cx - 0.008f * w, 0.222f * h),
            size = Size(0.016f * w, 0.056f * h),
        )

        // 瞭望平台：直角挑台（无圆角）
        drawRect(
            white,
            topLeft = Offset(cx - 0.152f * w, 0.305f * h),
            size = Size(0.304f * w, 0.048f * h),
        )

        // 塔身（上窄下宽）+ 两道镂空环带
        val tower = Path().apply {
            moveTo(cx - 0.072f * w, 0.348f * h)
            lineTo(cx + 0.072f * w, 0.348f * h)
            lineTo(cx + 0.142f * w, 0.885f * h)
            lineTo(cx - 0.142f * w, 0.885f * h)
            close()
        }
        drawPath(tower, white)
        clipPath(tower) {
            drawRect(BrandBlue, topLeft = Offset(0f, 0.475f * h), size = Size(w, 0.055f * h))
            drawRect(BrandBlue, topLeft = Offset(0f, 0.665f * h), size = Size(w, 0.055f * h))
        }

        // 两级直角基座：下沿与画布底边齐平（画布底边探入白框描边 1dp，白与白相融无缝隙）
        val upperHalf = 0.162f * w
        drawRect(
            white,
            topLeft = Offset(cx - upperHalf, 0.885f * h),
            size = Size(upperHalf * 2f, 0.048f * h),
        )
        val lowerHalf = LighthouseBaseHalfWidthRatio * w
        drawRect(
            white,
            topLeft = Offset(cx - lowerHalf, 0.933f * h),
            size = Size(lowerHalf * 2f, 0.067f * h),
        )
    }
}
