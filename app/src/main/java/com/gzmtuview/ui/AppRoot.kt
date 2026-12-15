package com.gzmtuview.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import com.gzmtuview.GmuApplication
import com.gzmtuview.ui.exams.ExamPageCache
import com.gzmtuview.CrashGuard
import com.gzmtuview.ui.glass.GlassDialog
import com.gzmtuview.ui.glass.LocalAppBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.gzmtuview.ui.schedule.SchedulePageCache
import com.gzmtuview.ui.sync.DailySync
import com.gzmtuview.data.net.isNetworkError
import com.gzmtuview.ui.login.LoginScreen
import com.gzmtuview.ui.schedule.ScheduleScreen
import com.gzmtuview.ui.update.UpdateCenter
import com.gzmtuview.ui.update.UpdateDialogHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 登录采集完成后的一镜到底请求：圆形按钮的圆心与初始半径（根坐标像素） */
private data class EnterReveal(val center: Offset, val startRadius: Float)

/**
 * 应用根：启动恢复会话 → 登录页或课表页。
 *
 * 当天首次打开不再拿全屏加载页拦人：本机有课表缓存就直接进课表看旧数据，
 * 「课表 + 周次日期 + 考试 + 成绩」的一次合并同步由 [DailySync] 在应用级作用域里跑，
 * 进度落在底栏尾部槽的同步圆钮上（见 AppShell 的 BarTrailing）。
 * 只有「本机一点数据都没有」（新装/清空数据）才需要联网确认会话，此时才显示启动加载页。
 */
@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val app = GmuApplication.deps(ctx)
    var restoring by remember { mutableStateOf(true) }
    var loggedIn by remember { mutableStateOf(false) }
    // 恢复态文案：只有「新装/清空数据」才会在这一段联网校验会话，那句话术对应的才是真实等待；
    // 有本机缓存时进门不请求网络，转圈只是磁盘读的时间。此段绝不能只剩一个光转圈。
    var restoringHint by remember { mutableStateOf("正在启动…") }
    // 会话失效被芯片送回登录页时的说明（主动退出登录不带这句）
    var reloginHint by remember { mutableStateOf<String?>(null) }
    // 登录进入动画：登录页与主界面短暂共存，主界面用从圆形按钮扩散的圆形裁剪揭示
    var showLoginLayer by remember { mutableStateOf(true) }
    var reveal by remember { mutableStateOf<EnterReveal?>(null) }
    val revealRadius = remember { Animatable(0f) }
    // 扩散波前的羽化高光：深色用白，浅色用品牌浅蓝，保证两种主题下都读得出"光"
    val revealGlow = if (isSystemInDarkTheme()) Color.White else Color(0xFF5FB0E8)
    val windowSize = LocalWindowInfo.current.containerSize
    // 主界面页面捕获层由根持有：AppScreen 的玻璃外壳与更新对话框共用同一份捕获源，
    // 更新对话框的玻璃面板才能折射其背后的真实页面（而不是一块纯色画布）
    val pageBackdrop = rememberLayerBackdrop()

    LaunchedEffect(Unit) {
        val cache = app.cache
        val store = app.store
        val freshToday = cache.hasFreshCacheToday()
        restoringHint = if (freshToday) "正在加载本地课表…" else "今日首次打开，正在获取最新数据…"
        loggedIn = runCatching {
            val creds = store.loadCredentials()
            val password = creds?.password
            when {
                creds == null || password == null -> false
                // 有本地数据先放进去看，同步在芯片里跑；断网/会话失效都不拦进门
                freshToday || cache.hasAnyCache() -> true
                else -> trySession(app, creds.username, password)
            }
        }.getOrDefault(false)
        showLoginLayer = !loggedIn
        restoring = false
    }

    // 一镜到底：主界面从圆形按钮扩散的圆里揭示，覆盖全屏后撤掉登录页
    LaunchedEffect(reveal) {
        val r = reveal ?: return@LaunchedEffect
        val w = windowSize.width.toFloat()
        val h = windowSize.height.toFloat()
        val maxR = hypot(
            max(r.center.x, w - r.center.x),
            max(r.center.y, h - r.center.y),
        ) + 2f
        revealRadius.snapTo(r.startRadius)
        revealRadius.animateTo(maxR, tween(560, easing = CubicBezierEasing(0.22f, 0f, 0f, 1f)))
        reveal = null
        showLoginLayer = false
    }

    // 上次崩溃日志展示（远程无 adb：用户截图即可反馈）
    var lastCrash by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(loggedIn, showLoginLayer) {
        // 进入动画走完（或冷启动直接进门）才起同步/更新检查；
        // 登录页在采集阶段已经启动过同步的，不重复跑
        if (!loggedIn || showLoginLayer) return@LaunchedEffect
        if (!DailySync.hasStarted) DailySync.start(app)
        // 每次启动查一次新版本（进程内一次）；有更新时才弹更新对话框
        UpdateCenter.autoCheck(ctx)
        val f = CrashGuard.lastCrashFile(app)
        if (f.exists()) {
            lastCrash = runCatching { f.readText() }.getOrNull()
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (restoring) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    restoringHint,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // 登录层在下、主界面在上：进入动画期间两者共存，主界面只在扩散的圆内绘制
            if (showLoginLayer) {
                LoginScreen(
                    hint = reloginHint,
                    onEnter = { center, radius ->
                        reloginHint = null
                        reveal = EnterReveal(center, radius)
                        loggedIn = true
                    },
                )
            }
            if (loggedIn) {
                val clip = reveal
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (clip != null) {
                                Modifier.drawWithContent {
                                    // 半径从按钮半径起跳：snap 到起始半径之前的首帧若用 0 半径，
                                    // 空路径裁剪会被当作"不裁剪"，整页会漏出 1-2 帧
                                    val radius = revealRadius.value.coerceAtLeast(clip.startRadius)
                                    clipPath(
                                        Path().apply {
                                            addOval(Rect(center = clip.center, radius = radius))
                                        },
                                    ) {
                                        this@drawWithContent.drawContent()
                                    }
                                    // 羽化高光：贴着圆缘的一圈柔光带，向内收拢、向外渐隐，
                                    // 把硬裁边盖成亮光波前；接近铺满屏幕时衰减消失
                                    val maxR = hypot(
                                        max(clip.center.x, size.width - clip.center.x),
                                        max(clip.center.y, size.height - clip.center.y),
                                    )
                                    val progress = (radius / maxR).coerceIn(0f, 1f)
                                    val glowAlpha = (1f - progress).pow(0.7f) * 0.85f
                                    if (glowAlpha > 0.02f) {
                                        val band = 18.dp.toPx() + radius * 0.12f
                                        val outer = radius + band
                                        val inner = ((radius - band) / outer).coerceIn(0f, 0.98f)
                                        val edge = (radius / outer).coerceIn(0f, 0.99f)
                                        val mid = inner + (edge - inner) * 0.6f
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colorStops = arrayOf(
                                                    0f to Color.Transparent,
                                                    inner to Color.Transparent,
                                                    mid to revealGlow.copy(alpha = glowAlpha * 0.35f),
                                                    edge to revealGlow.copy(alpha = glowAlpha),
                                                    1f to Color.Transparent,
                                                ),
                                                center = clip.center,
                                                radius = outer,
                                            ),
                                        )
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    MainTabs(
                        backdrop = pageBackdrop,
                        onLogout = {
                            CoroutineScope(Dispatchers.Main).launch {
                                app.store.clearCredentials()
                            }
                            // 在跑的同步作业属于旧会话，必须停；再清页面级缓存，
                            // 下个会话不残留上次课表/考试数据
                            DailySync.cancel()
                            SchedulePageCache.reset()
                            ExamPageCache.reset()
                            reveal = null
                            loggedIn = false
                            showLoginLayer = true
                        },
                        onRelogin = {
                            // 会话失效：不动凭据与缓存，只把用户送回登录页（芯片点了就重新同步）
                            DailySync.cancel()
                            SchedulePageCache.errorState.value = null
                            reloginHint = "教务系统会话已失效，请重新登录"
                            reveal = null
                            loggedIn = false
                            showLoginLayer = true
                        },
                    )
                }
            }
        }

        // 更新对话框：全屏浮层，内容之上、崩溃日志之下。
        // 背板复用主界面页面捕获层，玻璃面板折射真实页面内容；未登录（无捕获层）时退回纯色画布
        val updateFallbackSurface = MaterialTheme.colorScheme.surface
        val updateBackdrop = if (loggedIn) {
            pageBackdrop
        } else {
            rememberCanvasBackdrop { drawRect(updateFallbackSurface) }
        }
        UpdateDialogHost(backdrop = updateBackdrop)

        // 崩溃日志对话框必须【最后】组合才绘制在内容之上；且它位于 AppScreen 之外，
        // 必须就地提供 PageHost 与背板——否则 LocalPageHost 默认值抛错 → 每次启动死循环
        lastCrash?.let { stack ->
            val crashHost = remember { PageHost() }
            val surfaceColor = MaterialTheme.colorScheme.surface
            val crashBackdrop = rememberCanvasBackdrop {
                drawRect(surfaceColor)
            }
            CompositionLocalProvider(
                LocalPageHost provides crashHost,
                LocalAppBackdrop provides crashBackdrop,
            ) {
                GlassDialog(
                    visible = true,
                    onDismissRequest = {
                        CrashGuard.clear(app)
                        lastCrash = null
                    },
                    title = "检测到上次异常退出",
                    text = {
                        Text(
                            stack.take(1800),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.75f),
                        )
                    },
                    confirmText = "复制日志",
                    onConfirm = {
                        runCatching {
                            val cm = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", lastCrash ?: ""))
                        }
                        CrashGuard.clear(app)
                        lastCrash = null
                    },
                )
            }
        }
    }
}

/**
 * 本机一点缓存都没有时（新装/清空数据）才走这里：必须联网确认会话可用才能进门。
 * 先用一次轻量请求探活（教务年度列表），拿到的是"改版/密码错"这类业务错误就补登一次；
 * 纯网络错误直接判失败——没有缓存可展示，进主界面也只是对着空课表转圈。
 */
private suspend fun trySession(app: GmuApplication, username: String, password: String): Boolean =
    try {
        app.client.fetchYearList()
        true
    } catch (e: Exception) {
        if (isNetworkError(e)) {
            false
        } else {
            runCatching { app.client.login(username, password) }.isSuccess
        }
    }
