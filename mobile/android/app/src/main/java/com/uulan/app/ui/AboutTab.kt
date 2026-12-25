package com.uulan.app.ui

import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uulan.app.BuildConfig
import com.uulan.app.core.MainUiState
import com.uulan.app.core.SessionEngine
import com.uulan.app.core.UpdateUiState
import com.uulan.app.model.L10n
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun AboutTab(
    uiState: MainUiState,
    engine: SessionEngine,
    paddingValues: PaddingValues,
    scrollBehavior: ScrollBehavior,
) {
    val layoutDirection = LocalLayoutDirection.current
    val uriHandler = LocalUriHandler.current
    val codecs = uiState.codecSummary

    val startInset = paddingValues.calculateStartPadding(layoutDirection)
    val endInset = paddingValues.calculateEndPadding(layoutDirection)
    val topInset = paddingValues.calculateTopPadding()
    val bottomInset = paddingValues.calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .overScrollVertical(),
        overscrollEffect = null,
        contentPadding = PaddingValues(
            top = topInset + 8.dp,
            bottom = bottomInset + 20.dp,
            start = startInset + 12.dp,
            end = endInset + 12.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "app_info") {
            AboutCenteredGroup {
                SmallTitle(text = L10n.tr("uulan 远程桌面", "uulan Remote Desktop"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = L10n.tr("应用版本", "Version"),
                        summary = L10n.tr(
                            "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 协议 v2",
                            "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Protocol v2",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("定位与特性", "Overview"),
                        summary = L10n.tr(
                            "纯局域网直连、无中转服务器、硬件低延迟编解码与本地零延迟光标叠加",
                            "Direct LAN streaming with no relay server, low-latency hardware decode, and local zero-latency cursor",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("文件保存位置", "Downloads folder"),
                        summary = engine.downloadDirPath(),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "update") {
            val update = uiState.update
            AboutCenteredGroup {
                SmallTitle(text = L10n.tr("更新", "Updates"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = if (update.checking) L10n.tr("正在检查更新…", "Checking for updates…") else L10n.tr("检查更新", "Check for updates"),
                        summary = updateStatus(update),
                        onClick = { engine.checkUpdates(force = true) },
                    )
                    update.found?.let { found ->
                        BasicComponent(
                            title = L10n.tr("前往下载 ${found.label}", "Download ${found.label}"),
                            summary = (found.notes.map { "· $it" } + L10n.tr(
                                "在 GitHub 发布页下载 ${found.asset}，直接安装覆盖现在这个，设置和连过的电脑都会保留。",
                                "Download ${found.asset} from GitHub Releases and install over this version. Settings and saved hosts are kept.",
                            )).joinToString("\n"),
                            onClick = { runCatching { uriHandler.openUri(found.url) } },
                        )
                    }
                }
                Text(
                    text = L10n.tr(
                        "打开 app 时在后台查一次 GitHub 上的发布（最多 12 小时一次），只读版本号，不发送本机的任何信息。",
                        "Checks GitHub Releases in the background on launch (at most every 12 hours). Only reads the version number; no device data is sent.",
                    ),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        item(key = "ports_info") {
            AboutCenteredGroup {
                SmallTitle(text = L10n.tr("网络与端口", "Network & Ports"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = L10n.tr("控制与文件传输（TCP）", "Control & File Transfer (TCP)"),
                        summary = L10n.tr(
                            "默认端口 47800（握手、键鼠可靠指令、剪贴板与文件传输）",
                            "Default port 47800 (handshake, reliable input, clipboard, and file transfer)",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("音视频流与光标移动（UDP）", "Video, Audio & Cursor (UDP)"),
                        summary = L10n.tr(
                            "默认端口 47801（PORT+1，DSCP EF + NACK 重传，无抖动缓冲）",
                            "Default port 47801 (PORT+1, DSCP EF + NACK retransmission, no jitter buffer)",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("局域网设备发现（UDP）", "LAN Discovery (UDP)"),
                        summary = L10n.tr(
                            "默认端口 47802（PORT+2，局域网广播自动发现主机）",
                            "Default port 47802 (PORT+2, automatic LAN host discovery)",
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "codec_caps") {
            AboutCenteredGroup {
                SmallTitle(text = L10n.tr("本机 MediaCodec 硬件解码能力", "MediaCodec Hardware Decoding"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = L10n.tr("设备型号与系统", "Device & OS"),
                        summary = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    )
                    BasicComponent(
                        title = L10n.tr("H.264 (AVC) 解码器", "H.264 (AVC) Decoder"),
                        summary = buildString {
                            append(codecs?.h264Decoder ?: L10n.tr("未检测到", "Not detected"))
                            if (codecs?.h264LowLatency == true) append(L10n.tr(" · 支持 FEATURE_LowLatency", " · FEATURE_LowLatency"))
                            append(L10n.tr("\n实时上限：${codecs?.h264MaxRealTime ?: "未知"}", "\nMax real-time: ${codecs?.h264MaxRealTime ?: "Unknown"}"))
                        },
                    )
                    BasicComponent(
                        title = L10n.tr("HEVC (H.265) 解码器", "HEVC (H.265) Decoder"),
                        summary = buildString {
                            append(codecs?.hevcDecoder ?: L10n.tr("未检测到硬件 HEVC", "No hardware HEVC detected"))
                            if (codecs?.hevcLowLatency == true) append(L10n.tr(" · 支持 FEATURE_LowLatency", " · FEATURE_LowLatency"))
                            append(L10n.tr("\n实时上限：${codecs?.hevcMaxRealTime ?: "不可用"}", "\nMax real-time: ${codecs?.hevcMaxRealTime ?: "Unavailable"}"))
                            append(L10n.tr(
                                " · 4:4:4 硬解：${if (codecs?.hevc444Available == true) "支持" else "不支持"}",
                                " · 4:4:4 HW decode: ${if (codecs?.hevc444Available == true) "Supported" else "Not supported"}",
                            ))
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "gestures_guide") {
            AboutCenteredGroup {
                SmallTitle(text = L10n.tr("触控与外接键鼠手势", "Touch & Peripheral Gestures"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = L10n.tr("触控板模式（默认）", "Trackpad Mode (Default)"),
                        summary = L10n.tr(
                            "• 单指拖动：移动远程鼠标指针\n• 单指轻点：左键点击\n• 长按半秒后拖动（或双击并按住拖动）：左键拖拽\n• 双指轻点：右键点击\n• 双指滑动：滚轮（放大时双指平移）\n• 三指轻点：中键点击\n• 双指捏合：1x–4x 缩放画面",
                            "• One-finger drag: move remote cursor\n• One-finger tap: left click\n• Long-press & drag (or double-tap & hold): left drag\n• Two-finger tap: right click\n• Two-finger drag: scroll (or pan when zoomed)\n• Three-finger tap: middle click\n• Pinch: zoom 1x–4x",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("直触模式与虚拟鼠标", "Direct Touch & Virtual Mouse"),
                        summary = L10n.tr(
                            "• 单指轻点：直接点击点击位置；单指拖动：拖拽\n• 长按：右键点击（放大时单指平移，长按后拖动左键）\n• 可在控制面板开启「虚拟鼠标浮窗」辅助精准点击与滚轮",
                            "• One-finger tap: click where tapped; drag: drag\n• Long-press: right click (when zoomed: drag to pan, long-press drag to left-drag)\n• Enable floating mouse buttons in Controls for precise clicks and scrolling",
                        ),
                    )
                    BasicComponent(
                        title = L10n.tr("外接键盘与鼠标", "External Keyboard & Mouse"),
                        summary = L10n.tr(
                            "• 支持蓝牙/USB 鼠标悬停、左右中键及侧键、滚轮与游戏模式指针捕获\n• 支持外接键盘完整扫描码，控制 macOS 时可互换 Ctrl 与 Command",
                            "• Supports Bluetooth/USB mouse hover, left/right/middle/side buttons, scroll wheel, and Game Mode pointer capture\n• Full keyboard scancode support with Ctrl ↔ Command swap for macOS hosts",
                        ),
                    )
                }
            }
        }
    }
}

private fun updateStatus(u: UpdateUiState): String {
    val found = u.found
    return when {
        u.checking -> L10n.tr("正在连接 GitHub…", "Connecting to GitHub…")
        found != null -> buildString {
            append(L10n.tr("有新版本 ${found.label}", "Update available: ${found.label}"))
            if (found.date.isNotEmpty()) append(L10n.tr("（${found.date} 发布）", " (released ${found.date})"))
            if (found.version == u.skipped) append(L10n.tr("，已跳过", " (skipped)"))
        }
        u.error != null -> L10n.tr("检查失败：${u.error}", "Check failed: ${u.error}")
        u.checkedAt != 0L -> if (L10n.isEn) {
            "Up to date (checked " + SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date(u.checkedAt)) + ")"
        } else {
            "已是最新版本（" + SimpleDateFormat("M 月 d 日 HH:mm", Locale.CHINA).format(Date(u.checkedAt)) + " 检查）"
        }
        else -> L10n.tr("还没检查过，轻触检查", "Not checked yet; tap to check")
    }
}

@Composable
private fun AboutCenteredGroup(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}
