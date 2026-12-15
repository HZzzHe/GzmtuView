package com.gzmtuview.ui.feature

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.gzmtuview.GmuApplication
import com.gzmtuview.ui.ScreenScaffold
import com.gzmtuview.ui.settings.SettingsCard
import com.gzmtuview.ui.settings.SettingsPage
import com.gzmtuview.ui.settings.SettingsToggleRow
import com.gzmtuview.ui.glass.GlassDialog
import com.gzmtuview.ui.glass.LocalMiuixBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「通用」二级页：网络通道、更新检查与更新下载源（交互振动已拆到独立的「交互」页）。
 * 与设置主页同一 Miuix 设计语言（折叠顶栏 + 分组卡开关行）。
 */
@Composable
fun GeneralSettingsScreen(
    app: GmuApplication,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var loaded by remember { mutableStateOf(false) }
    var preferHttps by remember { mutableStateOf(true) }
    var autoCheckUpdate by remember { mutableStateOf(true) }
    // 更新下载源："gitee"（默认）/ "github"；另一源自动兜底
    var updateSource by remember { mutableStateOf("gitee") }
    var showSourceMenu by remember { mutableStateOf(false) }
    val sourceAnchor = rememberGlassPopupAnchor()
    var sourceRowBounds by remember { mutableStateOf(Rect.Zero) }
    // 重启确认（preferHttps 需要重建界面生效）
    var confirmRestart by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        preferHttps = app.store.loadPreferHttps()
        autoCheckUpdate = app.store.loadAutoCheckUpdate()
        updateSource = app.store.loadUpdateSource()
        loaded = true
    }

    ScreenScaffold(
        hideBottomBar = true,
        overlay = {
            GlassDialog(
                visible = confirmRestart,
                onDismissRequest = { confirmRestart = false },
                title = "重启生效",
                textString = "该设置（优先使用 https 通道）需要重启软件后才会生效。",
                confirmText = "立即重启",
                onConfirm = {
                    confirmRestart = false
                    val act = ctx as? Activity
                    if (act != null) {
                        act.recreate()
                    } else {
                        Toast.makeText(ctx, "已保存，重启后生效", Toast.LENGTH_SHORT).show()
                    }
                },
                dismissText = "稍后",
                onDismiss = { confirmRestart = false },
            )
            // 下载源下拉：GlassDropdownPopup 挂主窗口 overlay 槽，锚行与面板对齐
            Box(Modifier.fillMaxSize()) {
                GlassDropdownPopup(
                    show = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false },
                    anchorBounds = sourceRowBounds,
                    backdrop = LocalMiuixBackdrop.current,
                    anchor = sourceAnchor,
                ) {
                    GlassPopupItem(
                        text = "Gitee",
                        summary = "国内直连较快 · 默认",
                        selected = updateSource != "github",
                        onClick = {
                            showSourceMenu = false
                            updateSource = "gitee"
                            app.store.saveUpdateSource("gitee")
                        },
                    )
                    GlassPopupItem(
                        text = "GitHub",
                        summary = "备用线路",
                        selected = updateSource == "github",
                        onClick = {
                            showSourceMenu = false
                            updateSource = "github"
                            app.store.saveUpdateSource("github")
                        },
                    )
                }
                // 宿主没有 NavigationEvent 分发器时 Miuix 的返回处理不生效，补普通返回
                if (LocalNavigationEventDispatcherOwner.current == null) {
                    BackHandler(enabled = showSourceMenu) { showSourceMenu = false }
                }
            }
        },
    ) {
        SettingsPage(title = "通用", onBack = onBack) {
            Spacer(Modifier.height(8.dp))
            SettingsCard {
                SettingsToggleRow(
                    title = "优先使用 https 通道",
                    subtitle = "关闭后优先使用 http 通道，连接失败时自动改用 https（需重启生效）",
                    value = preferHttps,
                    loaded = loaded,
                    onChanged = {
                        preferHttps = it
                        app.store.savePreferHttps(it)
                        confirmRestart = true
                    },
                )
                SettingsToggleRow(
                    title = "自动检查更新",
                    subtitle = "每次启动时查询 GitHub Releases；关闭后不再自动检查，" +
                        "仍可在「设置 → 更新」手动检查",
                    value = autoCheckUpdate,
                    loaded = loaded,
                    onChanged = {
                        autoCheckUpdate = it
                        app.store.saveAutoCheckUpdate(it)
                    },
                )
                BasicComponent(
                    title = "更新下载源",
                    summary = "检查更新与下载安装包的首选来源，另一源自动兜底",
                    modifier = Modifier
                        .glassPopupAnchorRow(sourceAnchor)
                        .onGloballyPositioned { sourceRowBounds = it.boundsInWindow() },
                    endActions = {
                        // 值+箭头整行交给锚点：展开时一起淡出，并作为弹层收拢端点
                        Row(
                            modifier = Modifier.glassPopupAnchorValue(sourceAnchor),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (updateSource == "github") "GitHub" else "Gitee",
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.Outlined.ChevronRight,
                                null,
                                Modifier.size(17.dp).rotate(if (showSourceMenu) 90f else 0f),
                                tint = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.45f),
                            )
                        }
                    },
                    onClick = { showSourceMenu = true },
                    role = Role.DropdownList,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
