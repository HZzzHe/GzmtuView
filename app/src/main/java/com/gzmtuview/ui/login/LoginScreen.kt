package com.gzmtuview.ui.login

import android.os.SystemClock
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gzmtuview.GmuApplication
import com.gzmtuview.data.net.ZFException
import com.gzmtuview.ui.glass.CardGlassPipeline
import com.gzmtuview.ui.glass.DynamicGradientBackground
import com.gzmtuview.ui.glass.GlassActionButton
import com.gzmtuview.ui.glass.rememberCardBlurColors
import com.gzmtuview.ui.schedule.SchedulePageCache
import com.gzmtuview.ui.settings.GroupDivider
import com.gzmtuview.ui.settings.SectionLabel
import com.gzmtuview.ui.settings.settingsCardBase
import com.gzmtuview.ui.settings.settingsPageBase
import com.gzmtuview.ui.sync.DailySync
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 登录页：沿用 App 内「灰底 + 白卡 + 灰色小节标题 + 发丝分隔线」排版，
 * 输入行按体测页的「左标签 · 右输入」内联式（无浮起描边框），主按钮用玻璃 CTA。
 * 宽屏（平板/横屏）限宽 440dp 居中，避免输入行被拉成一条横贯全屏的长线。
 * 上半部空铅区放品牌字标（ASCII 字符场拼成的 GZMTU + VIEW 镂空长条），与账号卡同左缘；
 * 学号输入行中心对齐屏幕纵向中心，label/密码行/按钮由该锚点向下排布；
 * 小屏或键盘顶起时整体可滚动（adjustResize）。
 *
 * 进入动画：点登录后按钮从长条收成圆形并验证账号；通过后表单淡出、VIEW 镂空条
 * 拉长成与 GZMTU 同宽的状态条，条内学号与 LOADING 交替闪烁，此时后台采集课表；
 * 采集完成把圆形按钮的位置交给外壳，由外壳做扩散圆的一镜到底进入课表页。
 */
private enum class LoginPhase { Idle, Checking, Collecting }

/**
 * 登录后的课表采集：等课表可渲染（有本地课表或已有错误态）或整趟同步结束
 * （零请求快速路径 / 失败路径），先到即算完成；考试与成绩继续在后台跑。
 * 状态条至少完整闪一轮，避免缓存命中时动画一闪而过。
 */
private suspend fun awaitTimetableCollection(app: GmuApplication) {
    val startAt = SystemClock.uptimeMillis()
    DailySync.start(app)
    coroutineScope {
        val syncDone = launch { DailySync.awaitRunning() }
        val ready = launch {
            snapshotFlow {
                SchedulePageCache.loadedState.value || SchedulePageCache.errorState.value != null
            }.first { it }
        }
        select<Unit> {
            ready.onJoin {}
            syncDone.onJoin {}
        }
        ready.cancel()
        syncDone.cancel()
    }
    val spent = SystemClock.uptimeMillis() - startAt
    if (spent < 2400) delay(2400 - spent)
}

@Composable
fun LoginScreen(
    /** 采集完成：把圆形按钮的圆心与半径（根坐标）交给外壳播放一镜到底的进入动画 */
    onEnter: (center: Offset, radiusPx: Float) -> Unit,
    /** 会话失效跳回来时的一句话说明（占用下方原有的错误提示位，点登录即消失） */
    hint: String? = null,
) {
    val ctx = LocalContext.current
    val app = GmuApplication.deps(ctx)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var obscure by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(hint) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var phase by remember { mutableStateOf(LoginPhase.Idle) }
    // 圆形按钮在根坐标系里的位置与半径（进入动画的起点）
    var circleCenter by remember { mutableStateOf(Offset.Zero) }
    var circleRadius by remember { mutableFloatStateOf(0f) }

    // 学号是本机的、密码才是失效的那个：预填学号，用户只需重输密码
    LaunchedEffect(Unit) {
        runCatching { app.store.loadCredentials() }.getOrNull()?.let { c ->
            if (username.isEmpty()) username = c.username
        }
    }

    fun doLogin() {
        if (phase != LoginPhase.Idle) return
        usernameError = if (username.trim().isEmpty()) "请输入学号" else null
        passwordError = if (password.isEmpty()) "请输入密码" else null
        if (usernameError != null || passwordError != null) return
        loading = true
        phase = LoginPhase.Checking
        error = null
        // 先收键盘：入场动画需要整页空间，表单也回到无键盘布局里收缩
        focusManager.clearFocus()
        scope.launch {
            try {
                app.client.login(username.trim(), password)
                runCatching { app.store.saveCredentials(username.trim(), password) }
                // 登录已验证：长条拉长→状态闪字→后台采集课表→圆形按钮放大进入课表页
                phase = LoginPhase.Collecting
                awaitTimetableCollection(app)
                onEnter(circleCenter, circleRadius)
            } catch (e: ZFException) {
                error = if (e.authFailed) {
                    "${e.message}\n\n如已多次尝试失败，请先前往教务系统网页确认密码，避免账号被临时冻结。"
                } else {
                    e.message
                }
                phase = LoginPhase.Idle
                loading = false
            } catch (e: Exception) {
                error = "网络错误：$e"
                phase = LoginPhase.Idle
                loading = false
            }
        }
    }

    // 进入验证/采集态必须收键盘：部分输入法（Sogou）在「完成」回调里重新亮起键盘、
    // 甚至挂着重开输入会话，clearFocus 与 IMM hide 都会被压住；改由窗口级 insets
    // 控制器强收，并连发几拍覆盖输入法的延迟重新亮起
    val view = LocalView.current
    LaunchedEffect(phase) {
        if (phase == LoginPhase.Idle) return@LaunchedEffect
        var context: Context? = view.context
        while (context is ContextWrapper && context !is Activity) context = context.baseContext
        val window = (context as? Activity)?.window
        val insetsController = window?.let { WindowInsetsControllerCompat(it, view) }
        repeat(6) {
            focusManager.clearFocus()
            insetsController?.hide(WindowInsetsCompat.Type.ime())
            keyboard?.hide()
            delay(150)
        }
    }

    val formAlpha by animateFloatAsState(
        targetValue = if (phase == LoginPhase.Collecting) 0f else 1f,
        animationSpec = tween(240),
        label = "loginFormFade",
    )
    // 采集态表单已淡出：屏蔽触摸与无障碍焦点，避免盲点重新唤起键盘
    val formInputBlock = if (phase == LoginPhase.Collecting) {
        Modifier
            .clearAndSetSemantics { }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                            .changes.forEach { it.consume() }
                    }
                }
            }
    } else {
        Modifier
    }

    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val surfaceBase = settingsPageBase()
    val glass = isRuntimeShaderSupported()
    // 动态流光背景单独录制进采样层：输入卡只对它做磨砂，避免卡片自采样递归
    val bgBackdrop = rememberLayerBackdrop()
    val cardShape = remember { RoundedCornerShape(24.dp) }
    val cardColors = rememberCardBlurColors()
    val cardPipeline = remember(cardShape, cardColors) { CardGlassPipeline(cardShape, cardColors) }

    Box(Modifier.fillMaxSize()) {
        DynamicGradientBackground(
            isDark = dark,
            surface = surfaceBase,
            modifier = Modifier.fillMaxSize().layerBackdrop(bgBackdrop),
        )
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                // 边到边窗口下 adjustResize 不收缩窗口，需显式让出输入法高度：
                // 键盘弹起时 maxHeight 收缩，表单在可见区内重新居中，两行输入框保持完整可见。
                .imePadding(),
        ) {
            // 学号行中心落在屏幕纵向中心略偏下（label 块 + 学号行半高按经验预留 62dp）。
            // 字标区保底 150dp（字标实测约 140dp 高）：IME 弹出动画期间 lead 会短暂
            // 跌到内容高度以下，压缩会重建 VIEW 条的 ASCII 网格并重播入场动画
            // （手机竖屏高度充足不触发，平板横屏键盘弹出时必现）。
            val rawLead = (maxHeight / 2 - 62.dp).coerceAtLeast(150.dp)
            val density = LocalDensity.current
            val imeBottom = WindowInsets.ime.getBottom(density)
            val imeTarget = WindowInsets.imeAnimationTarget.getBottom(density)

            // 键盘高度变化（学号→密码会切换输入法类型、键盘高度不同）不再移动表单：
            // 键盘停稳后把 lead 钉在当前位置；IME 开始收起（动画目标归零）的当帧解钉，
            // 让表单随系统键盘帧同步回落。lead 不叠加手工 tween，运动曲线即系统键盘
            // 曲线，避免追帧补间造成的滞后、匀速感与收起时的拖尾。
            // 切栏时输入法会先把键盘瞬时收起、再动画展开；焦点刚切换的宽限期内
            // 视作瞬断保持钉住，免得表单跟着下落再上浮。
            var pinnedLead by remember { mutableStateOf<Dp?>(null) }
            // 钉住期间键盘若改过高度，解钉瞬间 lead 与按当前 IME 高度推算的位置存在
            // 高度差/2 的硬跳；把它记作修正量，在收起开头的 150ms 内衰减到 0。
            val releaseFix = remember { Animatable(0.dp, Dp.VectorConverter) }
            val fixScope = rememberCoroutineScope()
            val currentRawLead by rememberUpdatedState(rawLead)
            val currentImeBottom by rememberUpdatedState(imeBottom)
            val currentImeTarget by rememberUpdatedState(imeTarget)
            var lastFieldFocusAt by remember { mutableLongStateOf(0L) }

            fun releasePin() {
                pinnedLead?.let { pinned ->
                    pinnedLead = null
                    fixScope.launch {
                        releaseFix.snapTo(pinned - currentRawLead)
                        releaseFix.animateTo(0.dp, tween(150))
                    }
                }
            }

            LaunchedEffect(imeBottom, imeTarget) {
                val sinceFocus = SystemClock.uptimeMillis() - lastFieldFocusAt
                when {
                    imeBottom == 0 || imeTarget == 0 -> {
                        // 焦点刚在两栏间切换时，输入法会把键盘短暂收起再以新高度展开；
                        // 这个瞬断不算真收起，保持钉住，宽限期过后仍是收起才释放。
                        if (sinceFocus < 600) {
                            delay(600 - sinceFocus)
                            if (currentImeBottom == 0 || currentImeTarget == 0) releasePin()
                        } else {
                            releasePin()
                        }
                    }
                    // 键盘已停稳：钉住当前位置
                    pinnedLead == null && imeBottom - imeTarget in -1..1 ->
                        pinnedLead = currentRawLead
                    // 动画末帧未精确落到目标值时的兜底：最后一次变化后 80ms 仍无新帧
                    pinnedLead == null -> {
                        delay(80)
                        pinnedLead = currentRawLead
                    }
                }
            }
            val lead = pinnedLead ?: (rawLead + releaseFix.value)
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 字标占住原先的空铅区，表单纵向位置保持不变；字标在空铅区内垂直居中
                // widthIn 必须在 fillMaxWidth 之前：反过来时 fillMaxWidth 先把 min 撑满，
                // 440dp 上限失效，平板/横屏上字标与输入卡会被拉满整屏。
                Box(
                    Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .height(lead)
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BrandLockup(
                        collecting = phase == LoginPhase.Collecting,
                        account = username.trim(),
                    )
                }
                Column(
                    Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.graphicsLayer { alpha = formAlpha }) {
                        SectionLabel("教务系统账号")
                    }
                    // 考试页同款磨砂卡：卡面透明，对「只有动态背景」的采样层做 textureBlur
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = formAlpha }
                            .then(formInputBlock)
                            .then(
                                if (glass) {
                                    Modifier.drawBackdrop(backdrop = bgBackdrop, pipeline = cardPipeline)
                                } else {
                                    Modifier
                                },
                            ),
                        cornerRadius = 24.dp,
                        insideMargin = PaddingValues(0.dp),
                        colors = CardDefaults.defaultColors(
                            color = if (glass) Color.Transparent else settingsCardBase(),
                            contentColor = scheme.onSurface,
                        ),
                    ) {
                        AccountField(
                            label = "学号",
                            icon = Icons.Outlined.Person,
                            value = username,
                            error = usernameError,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            enabled = phase == LoginPhase.Idle,
                            onFocusChanged = { focused ->
                                if (focused) lastFieldFocusAt = SystemClock.uptimeMillis()
                            },
                            onValue = {
                                username = it
                                usernameError = null
                            },
                        )
                        GroupDivider()
                        AccountField(
                            label = "密码",
                            icon = Icons.Outlined.Lock,
                            value = password,
                            error = passwordError,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            enabled = phase == LoginPhase.Idle,
                            obscured = obscure,
                            onToggleObscure = { obscure = !obscure },
                            onSubmit = { doLogin() },
                            onFocusChanged = { focused ->
                                if (focused) lastFieldFocusAt = SystemClock.uptimeMillis()
                            },
                            onValue = {
                                password = it
                                passwordError = null
                            },
                        )
                    }

                    error?.let {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            it,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = scheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp)
                                .graphicsLayer { alpha = formAlpha },
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                    // 登录按钮：验证时从长条收成圆形（只留转圈），失败再展开回长条
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val buttonWidth by animateDpAsState(
                            targetValue = if (phase == LoginPhase.Idle) maxWidth else 52.dp,
                            animationSpec = tween(280, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                            label = "loginButtonWidth",
                        )
                        GlassActionButton(
                            label = if (loading) "登录中…" else "登 录",
                            icon = if (loading) null else Icons.AutoMirrored.Outlined.Login,
                            enabled = phase == LoginPhase.Idle,
                            loading = loading,
                            compact = phase != LoginPhase.Idle,
                            onClick = { doLogin() },
                            modifier = Modifier
                                .width(buttonWidth)
                                .onGloballyPositioned { coords ->
                                    val bounds = coords.boundsInRoot()
                                    circleCenter = bounds.center
                                    circleRadius = bounds.height / 2f
                                },
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "账号密码仅加密保存在本机系统安全存储中，\n仅用于登录教务系统查询本人课表。",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { alpha = formAlpha },
                    )
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }
}

/**
 * 账号输入行：左图标 + 标签 + 左对齐输入，密码行右侧带可见性切换。
 * 错误提示挂在行内下缘，与输入文字左缘对齐（图标 20 + 间隙 12 + 标签 38 + 间隙 12）。
 */
@Composable
private fun AccountField(
    label: String,
    icon: ImageVector,
    value: String,
    error: String?,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onValue: (String) -> Unit,
    enabled: Boolean = true,
    obscured: Boolean = false,
    onToggleObscure: () -> Unit = {},
    onSubmit: () -> Unit = {},
    onFocusChanged: (Boolean) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 13.dp)) {
        // 固定行高：两行的视觉高度必须一致（尾控件不得反撑高度）
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(label, fontSize = 16.sp, color = scheme.onSurface, modifier = Modifier.width(38.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        "必填",
                        fontSize = 16.sp,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.35f),
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValue,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.W500,
                        color = scheme.onSurface,
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    visualTransformation =
                        if (obscured) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) },
                )
            }
            if (keyboardType == KeyboardType.Password) {
                val eyeInteraction = remember { MutableInteractionSource() }
                val eyePressed by eyeInteraction.collectIsPressedAsState()
                Box(
                    Modifier
                        .padding(start = 4.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (eyePressed) scheme.onSurface.copy(alpha = 0.08f) else Color.Transparent
                        )
                        .clickable(interactionSource = eyeInteraction, indication = null) { onToggleObscure() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (obscured) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        if (obscured) "显示密码" else "隐藏密码",
                        Modifier.size(20.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (error != null) {
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                Spacer(Modifier.width(74.dp))
                Text(
                    error,
                    fontSize = 12.sp,
                    color = scheme.error,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}
