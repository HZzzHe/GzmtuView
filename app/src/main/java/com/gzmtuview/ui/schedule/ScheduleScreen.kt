package com.gzmtuview.ui.schedule

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.gzmtuview.GmuApplication
import com.gzmtuview.data.color.ensureCourseColorIndex
import com.gzmtuview.data.export.CsvExportResult
import com.gzmtuview.data.export.WakeupCsvExporter
import com.gzmtuview.data.model.skipKey
import com.gzmtuview.ui.glass.GlassTopBar
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import com.gzmtuview.ui.glass.LocalAppBackdrop
import com.gzmtuview.ui.glass.LocalMiuixBackdrop
import com.gzmtuview.ui.glass.LocalPageBackgroundBackdrop
import com.gzmtuview.ui.glass.KyantMiuixBackdrop
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.GlassIconButton as MiuixGlassIconButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Loop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.gzmtuview.widget.WidgetPusher
import com.gzmtuview.data.model.Course
import com.gzmtuview.data.model.HolidayAdjustCalendar
import com.gzmtuview.data.model.Semester
import com.gzmtuview.data.model.WeekDates
import com.gzmtuview.data.model.usableFor
import com.gzmtuview.data.net.ZFException
import com.gzmtuview.ui.LocalHostSuppressed
import com.gzmtuview.ui.LocalPageHost
import com.gzmtuview.ui.ScreenScaffold
import androidx.activity.compose.BackHandler
import com.gzmtuview.ui.sync.DailySync
import com.gzmtuview.ui.sync.SyncPhase
import com.gzmtuview.ui.wallpaper.Wallpaper
import kotlinx.coroutines.launch
import com.gzmtuview.ui.glass.GlassDialog
import com.gzmtuview.ui.glass.GlassPopupSelectableItem
import com.gzmtuview.ui.glass.Haptics
import com.gzmtuview.ui.glass.LiquidSlider
import com.gzmtuview.ui.theme.schedulePageBase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** 课表页：PageView 滑动切周 + 学期/周次面板 + 更多菜单。 */
/**
 * 课表页跨切页状态缓存：AnimatedContent 切走时页面销毁、remember 全部重置，
 * 返回时会闪现"正在获取课表/本学期暂无课程"并重新走加载——数据恢复与回写
 * 都走这个缓存，切回时立即呈现上次数据（initLoad 见缓存时跳过重复加载）。
 */
internal object SchedulePageCache {
    // snapshot state：MainActivity 冷启动预热（IO 线程写入）自动驱动 UI 更新，
    // 页面销毁重建时数据天然保留，无需 remember 层与回写
    val semestersState = mutableStateOf<List<Semester>>(emptyList())
    val selectedState = mutableStateOf<Semester?>(null)
    val coursesState = mutableStateOf<List<Course>>(emptyList())
    val studentNameState = mutableStateOf("")
    val weekDatesState = mutableStateOf<WeekDates?>(null)
    val courseColorIndexState = mutableStateOf<Map<String, Int>?>(null)
    val loadedState = mutableStateOf(false)
    val loadingState = mutableStateOf(true)
    /** 全屏错误态文案（无缓存可展示时由每日同步写入；有缓存时错误只体现在底栏芯片上） */
    val errorState = mutableStateOf<String?>(null)
    /** PC 课表接口失联、备用通道只拿到当前学期：提示可完整收录（进程内只弹一次） */
    val fallbackNoticeState = mutableStateOf(false)

    /** 登出时清空（下个会话重新加载） */
    fun reset() {
        semestersState.value = emptyList()
        selectedState.value = null
        coursesState.value = emptyList()
        studentNameState.value = ""
        weekDatesState.value = null
        courseColorIndexState.value = null
        errorState.value = null
        fallbackNoticeState.value = false
        loadedState.value = false
        loadingState.value = true
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    onLogout: () -> Unit,
    onNavigate: (Int) -> Unit = {},
    /** 每日同步判定会话已失效：芯片被点时回登录页（不清凭据，登录页会预填学号） */
    onRelogin: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val app = GmuApplication.deps(ctx)
    val scope = rememberCoroutineScope()

    // 数据状态直接委托页面缓存（跨切页/冷启动预热共享；登出时 reset）
    var semesters by SchedulePageCache.semestersState
    var selected by SchedulePageCache.selectedState
    var courses by SchedulePageCache.coursesState
    var studentName by SchedulePageCache.studentNameState
    var loading by SchedulePageCache.loadingState
    var error by SchedulePageCache.errorState
    var weekDates by SchedulePageCache.weekDatesState
    var courseColorIndex by SchedulePageCache.courseColorIndexState
    // 显示开关走 DataStore Flow 订阅：设置页切换后立即生效，无需重启
    var showStudentName by remember { mutableStateOf(false) }
    var showTeacherName by remember { mutableStateOf(true) }
    var showGridLines by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        app.store.displayPrefsFlow().collect { p ->
            showStudentName = p.showStudentName
            showTeacherName = p.showTeacherName
            showGridLines = p.showGridLines
        }
    }
    // 节假日调休（beta，默认关）：开启后课表按官方放假/补班重排
    var holidayAdjust by remember { mutableStateOf(false) }
    var showWeekJump by remember { mutableStateOf(false) }
    // 周次跳转对话框：先在对话框内选周次（暂存），点确认才提交
    var pendingWeekF by remember { mutableFloatStateOf(1f) }
    var showRefreshConfirm by remember { mutableStateOf(false) }
    // 会话失效/同步失败不再常驻角落芯片：阶段一到就弹一次说明对话框
    var showSyncFailInfo by remember { mutableStateOf(false) }
    var showReloginInfo by remember { mutableStateOf(false) }
    val syncPrompt = DailySync.prompt.value
    LaunchedEffect(syncPrompt) {
        when (syncPrompt) {
            SyncPhase.NeedLogin -> {
                showReloginInfo = true
                DailySync.prompt.value = null
            }
            SyncPhase.Failed -> {
                showSyncFailInfo = true
                DailySync.prompt.value = null
            }
            else -> {}
        }
    }
    var exportResult by remember { mutableStateOf<CsvExportResult?>(null) }
    // 每日同步的变化清单：进程级状态，切页/返回后仍会提示一次，直到用户确认
    val pendingChanges = DailySync.changed.value
    val fallbackNotice by SchedulePageCache.fallbackNoticeState

    val weekCount = weekDates?.weekCount ?: 20
    val pagerState = rememberPagerState(pageCount = { weekCount + 1 }, initialPage = 1)
    val currentPage = pagerState.currentPage // 0=全部，1..N=周
    val thisWeek = weekDates?.weekOf(LocalDate.now())?.coerceIn(1, weekCount)
    // 返回手势优先回本周课表（再次返回才交给外层：切 tab / 退出）；
    // 对话框与二级页浮层打开时让位，避免在浮层背后偷偷翻周
    val host = LocalPageHost.current
    BackHandler(
        enabled = thisWeek != null && currentPage != thisWeek &&
            !host.dialogActive && !LocalHostSuppressed.current,
    ) {
        scope.launch { pagerState.animateScrollToPage(thisWeek!!) }
    }

    // 定位当周：跳转不能写在取数分支里——冷启动预热（MainActivity）、缓存秒开、
    // 当日新鲜缓存直接 return 这几条路径都不经过 fetchAndApply，写漏的表现就是
    // 「打开软件停在第 1 周」。统一由这一个 effect 消费 weekDates：任何一条路径把
    // 周次日期送进状态都会定位一次，换学期（WeekDates 换实例）同理。
    // weekDates 为 null（拿不到开学日期）时不动，留在 initialPage=1。
    LaunchedEffect(weekDates) {
        val wd = weekDates ?: return@LaunchedEffect
        pagerState.scrollToPage(wd.weekOf(LocalDate.now()))
    }

    // 打开对话框时把当前值同步为暂存初值（周次跳转：全部页归到第 1 周）
    LaunchedEffect(showWeekJump) {
        if (showWeekJump) {
            pendingWeekF = currentPage.coerceIn(1, weekCount).toFloat()
        }
    }

    suspend fun ensureColorIndex(cs: List<Course>) {
        courseColorIndex = ensureCourseColorIndex(app.store, cs)
    }

    // 「不上了」标记集（Course.skipKey()）：课表半透明 + 小部件隐藏该课该天安排
    var skippedKeys by remember {
        mutableStateOf(app.store.loadSkippedCourses())
    }

    /** 推送桌面小部件数据（课表/开学日/颜色变化后的唯一出口，失败静默）。
     *  调休开关直接同步读偏好：小部件按当天日期自行重排，必须与开关当前值一致。 */
    fun pushWidget(cs: List<Course>, wd: WeekDates?) {
        WidgetPusher.push(ctx, cs, wd, courseColorIndex, skippedKeys, app.store.loadHolidayAdjust())
    }

    /** 标记/撤销某节课「不上了」（仅该日期当天）：持久化 + 半透明 + 小部件隐藏该课当天安排。 */
    fun toggleSkip(c: Course, date: LocalDate) {
        val key = c.skipKey(date)
        val next = if (key in skippedKeys) skippedKeys - key else skippedKeys + key
        skippedKeys = next
        scope.launch { app.store.saveSkippedCourses(next) }
        pushWidget(courses, weekDates)
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    suspend fun fetchAndApply(sem: Semester) {
        val prevWd = app.cache.load(sem)?.weekDates
        val (result, wd) = coroutineScope {
            val r = async { app.client.fetchSchedule(sem) }
            val w = async { app.client.fetchWeekDates() }
            r.await() to w.await()
        }
        // 诊断：教务实际返回的课表内容（课程数 + 全部课名，用于远程定位数据问题）
        android.util.Log.d(
            "ScheduleDiag",
            "fetchSchedule(${sem.label}) -> ${result.courses.size} 门: " +
                result.courses.joinToString("/") { "${it.name}(周${it.dayOfWeek}第${it.sections.firstOrNull()}节)" },
        )
        // 周次日期取失败/页面标着别的学期时沿用同学期上一份缓存：
        // 一次请求抖动不能把开学日抹掉（小部件与自动定位都靠它）
        val matchWd = wd.usableFor(sem, SchedulePageCache.semestersState.value.firstOrNull())
            ?: prevWd
        app.cache.save(sem, result, matchWd)
        courses = result.courses
        studentName = result.studentName
        weekDates = matchWd
        loading = false
        error = null
        ensureColorIndex(result.courses)
        pushWidget(result.courses, matchWd)
    }

    suspend fun loadSchedule(forceRefresh: Boolean = false) {
        val sem = selected ?: return
        val cached = app.cache.load(sem)
        if (!forceRefresh && cached != null && cached.fetchedAt == LocalDate.now()) {
            courses = cached.result.courses
            studentName = cached.result.studentName
            weekDates = cached.weekDates
            loading = false
            error = null
            ensureColorIndex(cached.result.courses)
            pushWidget(cached.result.courses, cached.weekDates)
            return
        }
        if (!forceRefresh && cached != null) {
            // 跨天旧缓存：先展示，后台更新
            courses = cached.result.courses
            studentName = cached.result.studentName
            weekDates = cached.weekDates
            loading = false
            error = null
            ensureColorIndex(cached.result.courses)
            pushWidget(cached.result.courses, cached.weekDates)
            scope.launch { runCatching { fetchAndApply(sem) } }
            return
        }
        loading = true
        error = null
        try {
            fetchAndApply(sem)
        } catch (e: ZFException) {
            loading = false
            error = e.message
        } catch (e: Exception) {
            loading = false
            error = "网络错误：$e"
        }
    }

    /**
     * 只读盘：把该学期的磁盘缓存铺到页面上。返回值表示"读到过缓存文件"，
     * 与"有没有课"无关（空课表也是有效数据，不该继续转圈）。
     * 联网一律交给 [com.gzmtuview.ui.sync.DailySync]，页面不再自己发请求。
     */
    suspend fun hydrateFromCache(): Boolean {
        val sems = app.cache.loadCachedSemestersWithData()
            .ifEmpty { app.cache.loadCachedSemesters() }
        if (sems.isEmpty()) return false
        semesters = sems
        val sem = selected ?: sems.first().also { selected = it }
        val cached = app.cache.load(sem) ?: return false
        courses = cached.result.courses
        studentName = cached.result.studentName
        weekDates = cached.weekDates
        ensureColorIndex(cached.result.courses)
        pushWidget(cached.result.courses, cached.weekDates)
        return true
    }

    suspend fun initLoad() {
        holidayAdjust = app.store.loadHolidayAdjust()
        // 切页返回：数据已从页面缓存恢复，所见即缓存
        if (SchedulePageCache.loadedState.value && courses.isNotEmpty()) {
            // 冷启动预热只搬课表与 loaded，颜色映射可能为空；不补的话首屏先画课名哈希
            // 兜底色，等每日同步写回映射色时整页换色
            if (courseColorIndex == null) ensureColorIndex(courses)
            loading = false
            return
        }
        // 当天首次打开不再全屏等课表：有旧缓存就先摆旧课表，同步进度落在底栏槽的芯片上。
        // 只有"连一个缓存文件都没有"（新装/清空数据后首启）才留在全屏加载，
        // 由每日同步决定结局——成功写入课程或写入全屏错误态。
        if (hydrateFromCache()) {
            SchedulePageCache.loadedState.value = true
            error = null
            loading = false
        } else {
            loading = DailySync.isRunning
        }
    }


    LaunchedEffect(Unit) { initLoad() }

    // —— "更多"菜单：Miuix 玻璃弹层（按钮为锚点，菜单/学期二级挂在 AppScreen overlay）——
    var menuOpen by remember { mutableStateOf(false) }
    val moreAnchor = rememberGlassPopupAnchor()

    // —— 玻璃对话框（手动刷新确认，官方 DialogContent 配方）——
    var refreshShow by remember { mutableStateOf(false) }
    // 课程详情对话框的选中课程与所在日期（ScheduleGrid 点击回调提升；"全部"页日期为 null）
    var detailCourse by remember { mutableStateOf<com.gzmtuview.data.model.Course?>(null) }
    var detailDate by remember { mutableStateOf<LocalDate?>(null) }
    var refreshShown by remember { mutableStateOf(false) }
    val refreshPop = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(refreshShow) {
        if (refreshShow) {
            refreshShown = true
            refreshPop.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 500f))
        } else if (refreshShown) {
            refreshPop.animateTo(0f, tween(durationMillis = 120))
            refreshShown = false
        }
    }

    ScreenScaffold(
        // 菜单玻璃浮层（主窗口坐标；Popup 子窗口内 drawBackdrop 采样坐标会错位）
        overlay = {
            ScheduleMoreMenu(
                open = menuOpen,
                anchor = moreAnchor,
                items = listOf(
                    ScheduleMenuItem("设置") { onNavigate(3) },
                    ScheduleMenuItem("导出课表 CSV") {
                        if (courses.isEmpty()) {
                            toast("当前暂无课表可导出")
                        } else {
                            scope.launch {
                                val out = WakeupCsvExporter.export(ctx, courses)
                                if (out == null) {
                                    toast("课表导出失败")
                                } else {
                                    exportResult = out
                                }
                            }
                        }
                    },
                    ScheduleMenuItem("学期选择", expandable = true) {},
                    // 工具箱不再占底栏位，入口收进「更多」；搜索已由底栏圆钮承担（dest=4）
                    ScheduleMenuItem("工具箱") { onNavigate(2) },
                    ScheduleMenuItem("手动刷新") { refreshShow = true },
                ),
                semesters = semesters,
                selectedSemester = selected,
                onSemesterSelect = { sem ->
                    menuOpen = false
                    if (sem != selected) {
                        selected = sem
                        scope.launch { loadSchedule() } // 换学期重载（内部可能自动定位当前周）
                    }
                },
                onDismiss = { menuOpen = false },
            )
        // 手动刷新确认（玻璃对话框，官方 DialogContent 配方）
        GlassDialog(
            visible = refreshShow,
            onDismissRequest = { refreshShow = false },
            title = "确认刷新？",
            textString = "刷新会重新访问教务系统获取最新数据。请勿频繁刷新，以免被服务器判定为异常行为。",
            confirmText = "确认刷新",
            onConfirm = {
                refreshShow = false
                scope.launch { loadSchedule(forceRefresh = true) }
            },
            dismissText = "取消",
            onDismiss = { refreshShow = false },
        )
        // 每日同步发现数据变了：玻璃对话框（原来的 Toast 会被切页销毁、也压不住底栏）
        GlassDialog(
            visible = pendingChanges.isNotEmpty(),
            onDismissRequest = { DailySync.changed.value = emptyList() },
            title = "数据有更新",
            textString = "本次同步检测到${pendingChanges.joinToString("、")}发生变化，" +
                "请留意最新的课程与安排。",
            confirmText = "知道了",
            onConfirm = { DailySync.changed.value = emptyList() },
            dismissText = null,
            onDismiss = { DailySync.changed.value = emptyList() },
        )
        // 备用通道只拿到当前学期：提示可完整收录补齐历史学期（等课表加载完再弹，不挡加载态）
        GlassDialog(
            visible = fallbackNotice && !loading,
            onDismissRequest = { SchedulePageCache.fallbackNoticeState.value = false },
            title = "学期列表不完整",
            textString = "教务 PC 课表接口暂不可用，已改用手机版备用通道，目前只能获取当前学期。" +
                "完整收录可补齐其他学期的课程、考试与成绩。",
            confirmText = "去完整收录",
            onConfirm = {
                SchedulePageCache.fallbackNoticeState.value = false
                onNavigate(4)
            },
            dismissText = "知道了",
            onDismiss = { SchedulePageCache.fallbackNoticeState.value = false },
        )
        // 会话失效：直接弹框引导重新登录（不再挂常驻芯片）
        GlassDialog(
            visible = showReloginInfo,
            onDismissRequest = { showReloginInfo = false },
            title = "需要重新登录",
            textString = "登录状态已失效。重新登录后才能继续同步课表、考试与成绩。",
            confirmText = "重新登录",
            onConfirm = {
                showReloginInfo = false
                onRelogin()
            },
            dismissText = "稍后",
            onDismiss = { showReloginInfo = false },
        )
        // 同步失败：说清楚现在看到的是缓存，并按需再跑一次
        GlassDialog(
            visible = showSyncFailInfo,
            onDismissRequest = { showSyncFailInfo = false },
            title = "同步失败",
            textString = "离线模式：展示本地缓存数据，联网后自动更新。",
            confirmText = "再试一次",
            onConfirm = {
                showSyncFailInfo = false
                DailySync.start(app)
            },
            dismissText = "关闭",
            onDismiss = { showSyncFailInfo = false },
        )
        // 周次跳转（液态玻璃对话框，两步式：先选周次，点「跳转」才提交）
        GlassDialog(
            visible = showWeekJump,
            onDismissRequest = { showWeekJump = false },
            title = "周次跳转",
            text = {
                val caption = MaterialTheme.colorScheme.onSurfaceVariant
                val week = pendingWeekF.roundToInt().coerceIn(1, weekCount)
                val currentWeek = weekDates?.weekOf(LocalDate.now())
                Text(
                    "周次 · 第 $week 周" + if (week == currentWeek) "（当前周）" else "",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = caption,
                )
                Spacer(Modifier.height(16.dp))
                // 折射整页捕获层：滑块按住时能看到真实课表网格（与壁纸一起被透镜扭曲）
                LiquidSlider(
                    value = { pendingWeekF },
                    onValueChange = { v ->
                        // 每跨一整周振一次（与上方「第 N 周」读数同档位，连续拖动不会每像素都响）
                        val prev = pendingWeekF.roundToInt().coerceIn(1, weekCount)
                        val next = v.roundToInt().coerceIn(1, weekCount)
                        if (next != prev) Haptics.tick()
                        pendingWeekF = v
                    },
                    valueRange = 1f..weekCount.toFloat(),
                    visibilityThreshold = 0.01f,
                    backdrop = LocalAppBackdrop.current,
                    // 与 GlassDialog 面板同档模糊：卡片可被折射，但保持对话框里的模糊观感
                    backdropBlur = if (isSystemInDarkTheme()) 8.dp else 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )
            },
            confirmText = "跳转",
            onConfirm = {
                showWeekJump = false
                val targetWeek = pendingWeekF.roundToInt().coerceIn(1, weekCount)
                scope.launch { pagerState.scrollToPage(targetWeek) }
            },
            dismissText = "取消",
            onDismiss = { showWeekJump = false },
        )
    exportResult?.let { res ->
        GlassDialog(
            visible = true,
            onDismissRequest = { exportResult = null },
            title = "课表已导出",
            text = {
                Column {
                    Text(
                        "已保存为 WakeUp 课程表兼容 CSV，可通过文件管理器或分享发送到 WakeUp 导入：",
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(0.68f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(res.displayPath, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmText = "分享",
            onConfirm = {
                exportResult = null
                val uri = res.shareUri
                if (uri != null) {
                    runCatching {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(android.content.Intent.createChooser(intent, "分享课表 CSV"))
                    }.onFailure { toast("无法调起分享") }
                }
            },
            dismissText = "复制路径",
            onDismiss = {
                exportResult = null
                runCatching {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("路径", res.displayPath))
                    toast("文件路径已复制")
                }
            },
        )
    }

    // 课程详情（玻璃对话框，从 ScheduleGrid 提升到 overlay 主窗口坐标）
    detailCourse?.let { c ->
        val date = detailDate
        val isSkipped = date != null && c.skipKey(date) in skippedKeys
        // 调休开启时该日可能整体放假/补班：手动「不上了」在放假日已无意义
        val holidayName = date?.let { if (holidayAdjust) HolidayAdjustCalendar.holidayName(it) else null }
        val makeup = date?.let { if (holidayAdjust) HolidayAdjustCalendar.makeupOf(it) else null }
        GlassDialog(
            visible = true,
            onDismissRequest = { detailCourse = null; detailDate = null },
            title = c.name,
            text = {
                val rows = mutableListOf(
                    "教师" to c.teacher,
                    "教室" to listOf(c.location, c.campus).filter { it.isNotEmpty() }.joinToString(" "),
                    "节次" to c.rawTime,
                    "周次" to c.weeksText,
                    "教学班" to c.className,
                    "课程性质" to c.type,
                    "学分" to (if (c.credit > 0) c.credit.toString() else ""),
                )
                // 按天标记：明示「不上了」只作用于这一次课
                if (date != null) {
                    rows.add(0, "本次日期" to "${date.monthValue}月${date.dayOfMonth}日")
                }
                when {
                    holidayName != null -> rows.add(0, "当天安排" to "${holidayName}放假，本节停课")
                    makeup != null -> {
                        val src = makeup.replaysDate
                        rows.add(
                            0,
                            "当天安排" to "调休补班，补 ${src.monthValue}月${src.dayOfMonth}日" +
                                "（周${"一二三四五六日"[src.dayOfWeek.value - 1]}）的课",
                        )
                    }
                }
                rows.filter { it.second.isNotEmpty() }.forEach { (label, value) ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.width(72.dp))
                        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            },
            // 「不上了」：仅该日期当天半透明 + 小部件不显示；再次点击同卡可「要上课」恢复。
            // "全部"页无具体日期，无法确定是哪一次课 → 不提供标记按钮
            neutralText = if (date == null || holidayName != null) null else if (isSkipped) "要上课" else "不上了",
            neutralColor = if (isSkipped) Color(0xFF34B87A) else Color(0xFFFC3C57),
            onNeutral = {
                if (date != null) toggleSkip(c, date)
                detailCourse = null
                detailDate = null
            },
            confirmText = "关闭",
            onConfirm = { detailCourse = null; detailDate = null },
        )
    }        },
    ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (Wallpaper.shown) Color.Transparent else schedulePageBase(),
                    ),
            ) {
                // 页内常驻顶栏（随页面参与切页/push 动画；玻璃按钮折射顶栏局部内容）。
                // 周次选择器与学期标题同行（titleTrailing），对齐紧凑顶栏
                GlassTopBar(
                    title = selected?.label ?: "课表",
                    // 壁纸显示期间顶栏不再铺不透明底：否则课表上方会出现一条实心色带
                    backgroundColor = if (Wallpaper.shown) Color.Transparent else schedulePageBase(),
                    // 顶栏直接落在壁纸上：标题/后缀按背板亮度自适应取深墨或亮墨
                    contentColor = Wallpaper.adaptiveInk(MaterialTheme.colorScheme.onSurface),
                    titleTrailing = {
                        Row(
                            Modifier
                                .clickable { if (semesters.isNotEmpty()) showWeekJump = true }
                                .padding(vertical = 4.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val sub = buildString {
                                if (showStudentName && studentName.isNotEmpty()) {
                                    append(studentName); append(" · ")
                                }
                                append(if (currentPage == 0) "全部课程" else "第 $currentPage 周")
                            }
                            val subInk = Wallpaper.adaptiveInk(MaterialTheme.colorScheme.onSurfaceVariant, variant = true)
                            Text(sub, fontSize = 12.sp, color = subInk)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.UnfoldMore, null, Modifier.size(14.dp), tint = subInk)
                        }
                    },
                    // 与系统相册对齐：右侧按钮离屏幕边缘留 18dp（默认 8dp 太贴边）
                    trailingEndPadding = 18.dp,
                ) {
                    // Miuix 玻璃按钮：既作弹层锚点（共享按钮表面/坐标），
                    // 打开期间由 anchor 隐藏本体并绘制替身，收起时缩回原位。
                    // 采样页面背景（底色/壁纸/压暗），不含页面内容与玻璃自身：
                    // 顶栏局部捕获层是透明的，玻璃材质拿不到背景、深浅色都显不出来。
                    val pageBackground = LocalPageBackgroundBackdrop.current
                    val moreBackdrop = remember(pageBackground) {
                        pageBackground?.let { KyantMiuixBackdrop(it) }
                    }
                    MiuixGlassIconButton(
                        onClick = {
                            Haptics.tap()
                            menuOpen = true
                        },
                        modifier = Modifier.glassPopupAnchor(moreAnchor, cornerRadius = 18.dp),
                        backdrop = moreBackdrop,
                        size = 36.dp,
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            "更多",
                            Modifier
                                .size(18.dp)
                                .glassPopupAnchorContent(moreAnchor),
                        )
                    }
                }
                // 离线不再有页内横幅：当日同步失败只由底栏那颗「同步失败」芯片说明，
                // 点它才展开说明对话框（避免横幅与芯片同时出现）。
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading -> Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            Text("正在获取课表，首次可能需检测可用学期...")
                        }
                        error != null -> Column(
                            Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(12.dp))
                            Text(error!!, textAlign = TextAlign.Center, fontSize = 14.sp)
                            Spacer(Modifier.height(16.dp))
                            FilledTonalButton(onClick = {
                                error = null
                                loading = true
                                DailySync.start(app)
                            }) { Text("重试") }
                        }
                        courses.isEmpty() -> Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Outlined.EventBusy, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(12.dp))
                            Text("本学期暂无课程")
                        }
                        else -> {
                            val wd = weekDates
                            Box(Modifier.fillMaxSize()) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    if (page == 0) {
                                        ScheduleGrid(
                                            courses = courses,
                                            showTeacherName = showTeacherName,
                                            showGridLines = showGridLines,
                                            courseColorIndex = courseColorIndex,
                                            skippedKeys = skippedKeys,
                                            onCourseDetail = { c, d -> detailCourse = c; detailDate = d },
                                        )
                                    } else {
                                        val dates = wd?.let { (1..7).map { d -> it.dateOf(page, d) } }
                                        ScheduleGrid(
                                            courses = courses,
                                            currentWeek = page,
                                            currentWeekDates = dates,
                                            showTeacherName = showTeacherName,
                                            showGridLines = showGridLines,
                                            courseColorIndex = courseColorIndex,
                                            skippedKeys = skippedKeys,
                                            holidayAdjust = holidayAdjust,
                                            weekDates = wd,
                                            onCourseDetail = { c, d -> detailCourse = c; detailDate = d },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
}

/** 课表页「更多」菜单项；行样式由 Miuix GlassPopupItem 负责。 */
private class ScheduleMenuItem(
    val label: String,
    /** true：不执行 [action]，点击展开学期二级弹层 */
    val expandable: Boolean = false,
    val action: () -> Unit,
)

/**
 * 「更多」菜单：Miuix 玻璃弹层。
 * - 一级 [GlassTransformPopup] 从「⋮」按钮长出；
 * - 「学期选择」行展开 [GlassSecondaryPopup] 二级，选完或返回即回落一级。
 * 背景采样：AppScreen 在菜单打开/收起期间用 Miuix layerBackdrop 记录页面
 * （见 [com.gzmtuview.ui.PageHost.miuixCapture]），弹层渲染在捕获层之外。
 */
@Composable
private fun ScheduleMoreMenu(
    open: Boolean,
    anchor: GlassPopupAnchor,
    items: List<ScheduleMenuItem>,
    semesters: List<Semester>,
    selectedSemester: Semester?,
    onSemesterSelect: (Semester) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val backdrop = LocalMiuixBackdrop.current
    var secondary by remember { mutableStateOf(false) }
    var stacked by remember { mutableStateOf(false) }
    // 触发行静止范围（窗口坐标）：打开二级前冻结，二级弹层按它展开
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    var frozenBounds by remember { mutableStateOf(Rect.Zero) }
    var primaryWidth by remember { mutableStateOf(GlassPopupDefaults.MinWidth) }
    // 一级收起时清掉二级，避免下次打开残留
    LaunchedEffect(open) { if (!open) secondary = false }
    // 宿主没有导航分发器时 Miuix 的预测性返回不生效，补一个普通返回
    if (LocalNavigationEventDispatcherOwner.current == null) {
        BackHandler(enabled = open) {
            if (secondary) secondary = false else onDismiss()
        }
    }

    Box(Modifier.fillMaxSize()) {
        GlassTransformPopup(
            show = open,
            onDismissRequest = onDismiss,
            anchor = anchor,
            backdrop = backdrop,
            anchorContent = {
                Icon(
                    Icons.Filled.MoreVert,
                    null,
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            },
            stacked = stacked,
            sizing = GlassPopupSizing(minWidth = 200.dp, maxWidth = 240.dp),
            onMeasured = { primaryWidth = with(density) { it.width.toDp() } },
        ) {
            items.forEach { item ->
                GlassPopupItem(
                    text = item.label,
                    showArrow = item.expandable,
                    // 箭头默认取 onSurfaceContainerVariant，在亮壁纸透出的灰色玻璃上
                    // 对比度不足（深色下约 1.2:1），与正文同色才清晰
                    summaryColor = MiuixTheme.colorScheme.onSurfaceContainer,
                    // 二级打开时箭头转向；预测性返回回收时跟随进度转回
                    arrowRotation = {
                        if (item.expandable && stacked) {
                            90f * (1f - anchor.secondaryBackProgress)
                        } else {
                            0f
                        }
                    },
                    modifier = if (item.expandable) {
                        Modifier.onGloballyPositioned {
                            if (!stacked) rowBounds = it.boundsInWindow()
                        }
                    } else {
                        Modifier
                    },
                    onClick = {
                        if (item.expandable) {
                            frozenBounds = rowBounds
                            stacked = true
                            secondary = true
                        } else {
                            onDismiss()
                            item.action()
                        }
                    },
                )
            }
        }
        GlassSecondaryPopup(
            show = secondary,
            onDismissRequest = { secondary = false },
            anchorBounds = frozenBounds,
            backdrop = backdrop,
            materialAnchor = anchor,
            sizing = GlassPopupSizing(minWidth = primaryWidth, maxWidth = 240.dp),
            onDismissFinished = { stacked = false },
        ) {
            // 标题行 = 被盖住的那一行：点它收回二级。
            // Miuix 文档/示例的二级菜单没有分隔线（标题行 + 选项行直接相接）；
            // 自绘线在深色玻璃上对比不足，且滚动条会从线上穿过，故与上游对齐不再画线。
            GlassPopupItem(
                text = "学期选择",
                showArrow = true,
                arrowRotation = { -90f },
                summaryColor = MiuixTheme.colorScheme.onSurfaceContainer,
                onClick = { secondary = false },
            )
            semesters.forEach { sem ->
                GlassPopupSelectableItem(
                    text = sem.label,
                    selected = sem == selectedSemester,
                    onClick = { onSemesterSelect(sem) },
                )
            }
        }
    }
}

/** 警示红：与考试页「回顾中」按钮同色（同步失败 / 重新登录芯片的底色） */
