package com.gzmtuview.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gzmtuview.GmuApplication
import com.gzmtuview.ui.PredictiveSlideOver
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.feature.AccountScreen
import com.gzmtuview.ui.feature.GeneralSettingsScreen
import com.gzmtuview.ui.feature.InteractionSettingsScreen
import com.gzmtuview.ui.feature.PersonalizeScreen
import com.gzmtuview.ui.feature.TimetableSettingsScreen
import com.gzmtuview.ui.feature.themeModeLabel
import com.gzmtuview.ui.theme.appCardBase
import com.gzmtuview.ui.theme.appPageBase
import com.gzmtuview.ui.update.UpdateCenter
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector

/** 版本号（与原生工程发布版本一致）。 */
const val kAppVersion = "v0.3.0"

/**
 * 页面基色（对照第三方设置页截图）：浅色为中性灰、深色为深灰，
 * 分组卡片在其上以近白/更亮一档浮起，形成"灰底 + 白卡"的简洁层次。
 * 浅色页面底为中性灰 [LightPageBase]，卡片为纯白；高亮屏上若分组轮廓过淡，
 * 可把页底再加深一档（如 #F0F0F0）。
 */
@Composable
internal fun settingsPageBase(): Color = appPageBase()

/** 分组卡片基色：与 [settingsPageBase] 相反的一档，构成浮起感。 */
@Composable
internal fun settingsCardBase(): Color = appCardBase()

/**
 * 设置页：按 Nexio 设置页的编排规律重组——根页只做导航目录，按语义分卡：
 * 账号（身份会话）→ 课表设置（显示与调休）→ 通用 / 个性化（应用偏好与外观）
 * → 检查更新 / 关于（应用自身），入口行自带当前状态摘要；开关与选项都在二级页。
 * Miuix 设置语言（对照 Miuix 文档示例）：折叠大标题玻璃顶栏 + 渐进模糊带 + 分组卡。
 *
 * 宽屏（平板）走 Nexio 式分屏：左栏列表常驻、右栏详情随选中项切换（只按宽度判定，
 * 不受「平板端 UI（Beta）」开关影响——关闭时也保持设置分屏）；
 * 手机仍是覆盖式 [PredictiveSlideOver]（子页跟手预测性返回）。
 */
@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    onNavigate: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val app = GmuApplication.deps(ctx)
    // 根页入口摘要（对齐 Nexio「入口行即状态」）：
    // 账号行显示当前学号；课表设置行反映调休重排是否开启；个性化行显示当前主题模式
    var accountName by remember { mutableStateOf<String?>(null) }
    var holidayAdjustOn by remember { mutableStateOf(false) }
    val themeMode by app.store.themeModeFlow().collectAsState(initial = app.store.loadThemeMode())
    LaunchedEffect(Unit) {
        accountName = runCatching { app.store.loadCredentials()?.username }.getOrNull()
        holidayAdjustOn = app.store.loadHolidayAdjust()
    }
    val accountSummary = accountName?.takeIf { it.isNotBlank() } ?: "未登录"
    val timetableSummary = if (holidayAdjustOn) {
        "显示设置 · 节假日调休重排已开启"
    } else {
        "显示设置与节假日调休重排"
    }
    val themeSummary = "壁纸与主题 · ${themeModeLabel(themeMode)}"

    // 设置分屏只按宽度判定：平板即使未开启「平板端 UI（Beta）」也保持左列表 + 右详情
    val isWide = LocalConfiguration.current.screenWidthDp >= 600
    if (isWide) {
        // 平板分屏：左 = 设置列表（选中高亮），右 = 详情；默认落在「账号」。
        // 左栏宽度按「屏幕宽」固定（非可用宽）：侧栏收回/展开只平移内容，
        // 内部布局不重排（对齐 Nexio 的 39% 屏宽口径），避免切换时抽搐。
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val leftWidth = (screenWidthDp * 0.39f).dp.coerceIn(300.dp, 480.dp)
        var detailKey by rememberSaveable { mutableStateOf("account") }
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(leftWidth).fillMaxHeight()) {
                ScreenScaffold(hideBottomBar = true) {
                    SettingsHome(
                        updateChecking = UpdateCenter.checking,
                        accountSummary = accountSummary,
                        timetableSummary = timetableSummary,
                        themeSummary = themeSummary,
                        onBack = { onNavigate(0) },
                        selectedKey = detailKey,
                        onOpenAccount = { detailKey = "account" },
                        onOpenTimetable = { detailKey = "timetable" },
                        onOpenInteraction = { detailKey = "interaction" },
                        onOpenGeneral = { detailKey = "general" },
                        onOpenPersonalization = { detailKey = "personalization" },
                        onOpenAbout = { detailKey = "about" },
                        onOpenUpdate = { detailKey = "update" },
                    )
                }
            }
            // Nexio 式发丝分隔线：两栏各自独立滚动
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(0.6.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                CompositionLocalProvider(LocalSettingsEmbedded provides true) {
                    when (detailKey) {
                        "account" -> AccountScreen(
                            app = app,
                            onLogout = onLogout,
                            onBack = {},
                        )
                        "timetable" -> TimetableSettingsScreen(app = app, onBack = {})
                        "interaction" -> InteractionSettingsScreen(app = app, onBack = {})
                        "general" -> GeneralSettingsScreen(app = app, onBack = {})
                        "personalization" -> PersonalizeScreen(app = app, onBack = {})
                        "about" -> AboutScreen(onBack = {})
                        "update" -> UpdateScreen(onBack = {})
                    }
                }
            }
        }
        return
    }

    // —— 手机：覆盖式设置页 ——
    var sub by remember { mutableStateOf<String?>(null) }
    // 二级子页：覆盖式父页常驻 + 子页浮层，支持跟手预测性返回。
    // 主页「返回」回课表主 tab 交由 MainTabs 外层预测性返回容器接管。
    PredictiveSlideOver(
        childKey = sub,
        onRequestClose = { sub = null },
        parent = {
            ScreenScaffold(hideBottomBar = true) {
                SettingsHome(
                    updateChecking = UpdateCenter.checking,
                    accountSummary = accountSummary,
                    timetableSummary = timetableSummary,
                    themeSummary = themeSummary,
                    onBack = { onNavigate(0) },
                    selectedKey = null,
                    onOpenAccount = { sub = "account" },
                    onOpenTimetable = { sub = "timetable" },
                    onOpenInteraction = { sub = "interaction" },
                    onOpenGeneral = { sub = "general" },
                    onOpenPersonalization = { sub = "personalization" },
                    onOpenAbout = { sub = "about" },
                    onOpenUpdate = { sub = "update" },
                )
            }
        },
        child = { key ->
            when (key) {
                "account" -> AccountScreen(
                    app = app,
                    onLogout = {
                        sub = null
                        onLogout()
                    },
                    onBack = { sub = null },
                )

                "timetable" -> TimetableSettingsScreen(app = app, onBack = { sub = null })

                "interaction" -> InteractionSettingsScreen(app = app, onBack = { sub = null })

                "general" -> GeneralSettingsScreen(app = app, onBack = { sub = null })

                "personalization" -> PersonalizeScreen(app = app, onBack = { sub = null })

                "about" -> AboutScreen(onBack = { sub = null })

                "update" -> UpdateScreen(onBack = { sub = null })
            }
        },
    )
}

/**
 * 设置主页：Nexio 式纯导航目录——按语义分卡、无小节标题，卡间距 12dp：
 * 账号（单行成卡）→ 课表设置（单行成卡）→ 交互 / 通用 / 个性化（偏好卡）→
 * 检查更新 / 关于应用（应用卡）。
 */
@Composable
private fun SettingsHome(
    updateChecking: Boolean,
    accountSummary: String,
    timetableSummary: String,
    themeSummary: String,
    onBack: () -> Unit,
    selectedKey: String?,
    onOpenAccount: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenInteraction: () -> Unit,
    onOpenGeneral: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenUpdate: () -> Unit,
) {
    SettingsPage(title = "设置", onBack = onBack, expandable = true) {
        Spacer(Modifier.height(8.dp))
        // 账号：身份与会话
        SettingsCard {
            SettingsMiuixRow(
                title = "账号",
                summary = accountSummary,
                icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                accent = SettingsAccents.Blue,
                selected = selectedKey == "account",
                onClick = onOpenAccount,
            )
        }

        Spacer(Modifier.height(12.dp))
        // 课表设置：课表/考试的显示项与节假日调休重排
        SettingsCard {
            SettingsMiuixRow(
                title = "课表设置",
                summary = timetableSummary,
                icon = MiuixIcons.Symbol.BookCourseSchedule.toImageVector(),
                accent = SettingsAccents.Green,
                selected = selectedKey == "timetable",
                onClick = onOpenTimetable,
            )
        }

        Spacer(Modifier.height(12.dp))
        // 偏好：交互（振动反馈）→ 通用（网络与更新）→ 外观（个性化）
        SettingsCard {
            SettingsMiuixRow(
                title = "交互",
                summary = "按钮、开关与滑块的轻微振动反馈",
                icon = Icons.Outlined.TouchApp,
                accent = SettingsAccents.Orange,
                selected = selectedKey == "interaction",
                onClick = onOpenInteraction,
            )
            SettingsMiuixRow(
                title = "通用",
                summary = "网络通道与更新检查",
                icon = MiuixIcons.Symbol.Tune.toImageVector(),
                accent = SettingsAccents.Gray,
                selected = selectedKey == "general",
                onClick = onOpenGeneral,
            )
            SettingsMiuixRow(
                title = "个性化",
                summary = themeSummary,
                icon = MiuixIcons.Symbol.SystemPersonalization.toImageVector(),
                accent = SettingsAccents.Purple,
                selected = selectedKey == "personalization",
                onClick = onOpenPersonalization,
            )
        }

        Spacer(Modifier.height(12.dp))
        // 应用：更新与关于
        SettingsCard {
            SettingsMiuixRow(
                title = "更新",
                summary = if (updateChecking) "检查中…" else "当前 $kAppVersion",
                icon = MiuixIcons.Symbol.SystemUpdate.toImageVector(),
                accent = SettingsAccents.Green,
                selected = selectedKey == "update",
                onClick = onOpenUpdate,
            )
            SettingsMiuixRow(
                title = "关于应用",
                summary = "版本信息、项目主页与开源许可",
                icon = MiuixIcons.Symbol.Info.toImageVector(),
                accent = SettingsAccents.Gray,
                selected = selectedKey == "about",
                onClick = onOpenAbout,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** 近白圆角分组容器：裁剪子项按压高光到圆角内（捕获层子树内仅用色彩级 alpha，不用投影）。 */
@Composable
internal fun SettingsGroup(
    cardColor: Color = settingsCardBase(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardColor),
        content = content,
    )
}

/** 组内发丝分隔线：左侧缩进对齐标题（行水平内边距）。 */
@Composable
internal fun GroupDivider() {
    HorizontalDivider(
        Modifier.padding(start = 16.dp, end = 16.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** 分组上方的小节标题（灰字，对齐行文字左缘）。 */
@Composable
internal fun SectionLabel(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier.padding(start = 16.dp, bottom = 10.dp),
    )
}

/**
 * 纯文字设置行：标题（+可选副标题）+ 浅灰 chevron 或自定义 trailing（如开关）。
 * 点按高光用色彩级 alpha（[MutableInteractionSource] 驱动），不使用涟漪/投影。
 * [titleColor] 覆盖标题色（如退出登录用 error）。
 */
@Composable
internal fun SettingsRow(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    titleColor: Color? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressBg by animateFloatAsState(if (pressed && onClick != null) 0.05f else 0f, tween(140))
    Row(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null) { onClick() }
                } else {
                    Modifier
                },
            )
            .background(scheme.onSurface.copy(alpha = pressBg))
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor ?: scheme.onSurface,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    fontSize = 12.5.sp,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 16.sp,
                )
            }
        }
        when {
            trailing != null -> {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
            showChevron -> {
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Outlined.ChevronRight,
                    null,
                    Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.45f),
                )
            }
        }
    }
}

/** 复制文本到剪贴板。 */
fun Context.copyToClipboard(label: String, text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}