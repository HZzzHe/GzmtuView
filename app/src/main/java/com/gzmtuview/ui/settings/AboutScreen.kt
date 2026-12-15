package com.gzmtuview.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gzmtuview.data.net.ProjectRepo
import com.gzmtuview.ui.PredictiveSlideOver
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.glass.GlassDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「关于应用」二级页：版本信息、项目主页、开源许可（三级页）与应用说明。
 * Miuix 设置语言（折叠顶栏 + 分组卡）；开源许可在页内再叠一层覆盖页。
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    // 内容与可见性分离：退场动画期间 GlassDialog 仍组合正文，
    // 关闭时若把 url 一并清空，文字会先于面板消失（曾表现为「访问 ？」）
    var confirmUrl by remember { mutableStateOf("") }
    var confirmUrlVisible by remember { mutableStateOf(false) }
    var sub by remember { mutableStateOf<String?>(null) }
    // 未配置 ProjectRepo.SLUG / GITEE_SLUG 时对应入口不出现，也不请求任何仓库地址
    val homeUrl = ProjectRepo.homeUrl
    val giteeUrl = if (ProjectRepo.GITEE_SLUG.isBlank()) {
        null
    } else {
        "https://gitee.com/${ProjectRepo.GITEE_SLUG}"
    }

    PredictiveSlideOver(
        childKey = sub,
        onRequestClose = { sub = null },
        parent = {
            ScreenScaffold(
                hideBottomBar = true,
                // 玻璃对话框必须挂主窗口 overlay 槽（Popup 取色错位、捕获层内自采样崩溃）
                overlay = {
                    ProjectUrlConfirmDialog(
                        ctx = ctx,
                        visible = confirmUrlVisible,
                        url = confirmUrl,
                        onDismiss = { confirmUrlVisible = false },
                    )
                },
            ) {
                SettingsPage(title = "关于应用", onBack = onBack) {
                    Spacer(Modifier.height(8.dp))
                    SettingsCard {
                        SettingsMiuixRow(
                            title = "GZMTU View",
                            summary = kAppVersion,
                            icon = MiuixIcons.Symbol.Info.toImageVector(),
                            accent = SettingsAccents.Gray,
                            showChevron = false,
                        )
                        if (homeUrl != null) {
                            SettingsMiuixRow(
                                title = "项目主页",
                                summary = homeUrl.removePrefix("https://"),
                                icon = MiuixIcons.Symbol.Link.toImageVector(),
                                accent = SettingsAccents.Blue,
                                onClick = {
                                    confirmUrl = homeUrl
                                    confirmUrlVisible = true
                                },
                            )
                        }
                        if (giteeUrl != null) {
                            SettingsMiuixRow(
                                title = "Gitee 主页",
                                summary = giteeUrl.removePrefix("https://"),
                                icon = MiuixIcons.Symbol.Link.toImageVector(),
                                accent = SettingsAccents.Red,
                                onClick = {
                                    confirmUrl = giteeUrl
                                    confirmUrlVisible = true
                                },
                            )
                        }
                        SettingsMiuixRow(
                            title = "开源许可",
                            summary = "第三方组件、MiSans 字体与许可全文",
                            icon = MiuixIcons.Symbol.Document.toImageVector(),
                            accent = SettingsAccents.Orange,
                            onClick = { sub = "license" },
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "本应用为个人项目，非学校官方项目，仅限用于学习和研究目的。\n" +
                            "课表、考试、成绩数据缓存当天有效；当天内再次打开不会重复访问教务系统，" +
                            "如需获取最新变动，请在课表页或考试页点击刷新按钮手动更新。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        },
        child = { key ->
            when (key) {
                "license" -> LicensesScreen(onBack = { sub = null })
            }
        },
    )
}

/** 「项目主页」确认对话框（GitHub / Gitee 共用）：url 在退场动画期间保持不变。 */
@Composable
private fun ProjectUrlConfirmDialog(
    ctx: Context,
    visible: Boolean,
    url: String,
    onDismiss: () -> Unit,
) {
    val display = url.removePrefix("https://")
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "项目主页",
        textString = "是否打开浏览器访问 $display ？",
        confirmText = "打开",
        onConfirm = {
            runCatching {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                Toast.makeText(
                    ctx,
                    "无法打开浏览器，请手动访问 $display",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            onDismiss()
        },
        dismissText = "取消",
        onDismiss = onDismiss,
    )
}
