package com.uulan.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uulan.app.core.MainUiState
import com.uulan.app.core.SessionEngine
import com.uulan.app.model.Appearance
import com.uulan.app.model.AppLanguage
import com.uulan.app.model.CodecPref
import com.uulan.app.model.FPS_CHOICES
import com.uulan.app.model.L10n
import com.uulan.app.model.Quality
import com.uulan.app.model.Resolution
import com.uulan.app.model.ToolbarHiding
import com.uulan.app.model.TouchMode
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.roundToInt

@Composable
fun SettingsTab(
    uiState: MainUiState,
    engine: SessionEngine,
    paddingValues: PaddingValues,
    scrollBehavior: ScrollBehavior,
) {
    val layoutDirection = LocalLayoutDirection.current
    val settings = uiState.config.settings
    val mobile = uiState.mobilePrefs
    val appearance = uiState.config.ui.appearance
    val privacyImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) engine.setPrivacyImageFromUri(uri)
    }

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
        item(key = "video_quality") {
            SettingsCenteredGroup {
                SmallTitle(text = L10n.tr("画质与编码", "Quality & Codec"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    WindowDropdownPreference(
                        title = L10n.tr("目标帧率", "Target frame rate"),
                        items = FPS_CHOICES.map { "$it fps" },
                        selectedIndex = FPS_CHOICES.indexOf(settings.fps).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateSettings { it.copy(fps = FPS_CHOICES[idx]) }
                        },
                    )
                    WindowDropdownPreference(
                        title = L10n.tr("画质档位", "Quality preset"),
                        summary = L10n.tr("只影响压缩程度（码率），不改变画面大小", "Changes compression (bitrate) only, not resolution"),
                        items = Quality.entries.map { it.label },
                        selectedIndex = Quality.entries.indexOf(settings.quality).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateSettings { it.copy(quality = Quality.entries[idx]) }
                        },
                    )
                    if (settings.quality == Quality.Custom) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = L10n.tr("自定义码率", "Custom bitrate"),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${settings.customMbps} Mbit/s",
                                    fontSize = 14.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Slider(
                                value = ((settings.customMbps - 2f) / 398f).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    val mbps = (2f + frac * 398f).roundToInt().coerceIn(2, 400)
                                    engine.updateSettings { it.copy(customMbps = mbps) }
                                },
                            )
                        }
                    }
                    val hevcAvailable = uiState.codecSummary?.hevcAvailable != false
                    val codecItems = CodecPref.entries.map { c ->
                        if (c == CodecPref.Hevc && !hevcAvailable) L10n.tr("${c.label}（本机不支持硬解）", "${c.label} (no HW decode)") else c.label
                    }
                    val effectiveCodecIdx = if (!hevcAvailable && settings.codec == CodecPref.Hevc) {
                        0
                    } else {
                        CodecPref.entries.indexOf(settings.codec).coerceAtLeast(0)
                    }
                    WindowDropdownPreference(
                        title = L10n.tr("视频编码", "Video codec"),
                        summary = if (hevcAvailable) {
                            L10n.tr(
                                "自动模式优先用 HEVC，对方显卡编 HEVC 更慢时用 H.264",
                                "Auto prefers HEVC and falls back to H.264 when faster on the host",
                            )
                        } else {
                            L10n.tr(
                                "当前设备不支持 HEVC 硬件解码，已限制使用 H.264",
                                "This device lacks HEVC hardware decode; limited to H.264",
                            )
                        },
                        items = codecItems,
                        selectedIndex = effectiveCodecIdx,
                        onSelectedIndexChange = { idx ->
                            val picked = CodecPref.entries[idx]
                            if (picked == CodecPref.Hevc && !hevcAvailable) return@WindowDropdownPreference
                            engine.updateSettings { it.copy(codec = picked) }
                        },
                    )
                    val hevc444Supported = uiState.codecSummary?.hevc444Available == true
                    val allow444 = hevc444Supported && settings.codec != CodecPref.H264
                    SwitchPreference(
                        title = L10n.tr("4:4:4 清晰文字（办公/代码）", "4:4:4 Clear Text (Office/Code)"),
                        summary = when {
                            !hevc444Supported -> L10n.tr("当前设备不支持 4:4:4 硬件解码", "This device does not support 4:4:4 HW decode")
                            settings.codec == CodecPref.H264 -> L10n.tr("仅 H.265 (HEVC) 支持 4:4:4，请切换为自动或 HEVC", "Requires HEVC; switch codec to Auto or HEVC")
                            else -> L10n.tr("需要双方硬件编解码支持，不支持时自动回退 4:2:0", "Requires HW support on both sides; falls back to 4:2:0")
                        },
                        checked = allow444 && settings.chroma444,
                        enabled = allow444,
                        onCheckedChange = { on ->
                            if (allow444) {
                                engine.updateSettings { it.copy(chroma444 = on) }
                            }
                        },
                    )
                    WindowDropdownPreference(
                        title = L10n.tr("传输分辨率上限", "Max stream resolution"),
                        summary = L10n.tr(
                            "默认按手机屏幕的大小传，放大时自动更清楚。对方显卡编码太慢、帧率上不去时可以限制",
                            "Streams at device size by default and sharpens when zoomed. Lower if the host encoder struggles",
                        ),
                        items = Resolution.entries.map { it.label },
                        selectedIndex = Resolution.entries.indexOf(settings.maxResolution).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateSettings { it.copy(maxResolution = Resolution.entries[idx]) }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "audio_clipboard") {
            SettingsCenteredGroup {
                SmallTitle(text = L10n.tr("声音与剪贴板", "Audio & Clipboard"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = L10n.tr("传输系统声音", "Audio"),
                        summary = L10n.tr("48 kHz 立体声低延迟音频流", "Low-latency 48 kHz stereo audio"),
                        checked = settings.audio,
                        onCheckedChange = { on ->
                            engine.updateSettings { it.copy(audio = on) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("剪贴板同步", "Clipboard sync"),
                        summary = L10n.tr("文本双向同步，支持文件剪贴板收发", "Two-way text and file clipboard sync"),
                        checked = settings.clipboard,
                        onCheckedChange = { on ->
                            engine.updateSettings { it.copy(clipboard = on) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("光标画进视频", "Render cursor in video"),
                        summary = L10n.tr("关闭时本地叠加绘制远程光标以获得最低延迟", "Off draws the cursor locally for lowest latency"),
                        checked = settings.cursorInVideo,
                        onCheckedChange = { on ->
                            engine.updateSettings { it.copy(cursorInVideo = on) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("Ctrl 与 Command 互换", "Swap Ctrl and Command"),
                        summary = L10n.tr("外接键盘控制不同系统主机时自动映射快捷键", "Maps shortcuts when controlling a different OS"),
                        checked = settings.swapCtrlCmd,
                        onCheckedChange = { on ->
                            engine.updateSettings { it.copy(swapCtrlCmd = on) }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "touch_control") {
            SettingsCenteredGroup {
                SmallTitle(text = L10n.tr("触控与操控", "Touch & Controls"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    WindowDropdownPreference(
                        title = L10n.tr("默认操控模式", "Default touch mode"),
                        summary = mobile.touchMode.note,
                        items = TouchMode.entries.map { it.label },
                        selectedIndex = TouchMode.entries.indexOf(mobile.touchMode).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateMobilePrefs { it.copy(touchMode = TouchMode.entries[idx]) }
                        },
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = L10n.tr("指针速度", "Pointer speed"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${String.format("%.2f", mobile.sensitivity)}×",
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Slider(
                            value = ((mobile.sensitivity - 0.25f) / 2.25f).coerceIn(0f, 1f),
                            onValueChange = { frac ->
                                val sens = (0.25f + frac * 2.25f).coerceIn(0.25f, 2.5f)
                                val snapped = (sens * 20f).roundToInt() / 20f
                                engine.updateMobilePrefs { it.copy(sensitivity = snapped) }
                            },
                        )
                    }
                    SwitchPreference(
                        title = L10n.tr("显示鼠标按键", "Show mouse buttons"),
                        summary = L10n.tr("鼠标指针模式下，在画面上显示左键、右键、中键和滚轮", "Shows left/right/middle buttons and wheel in Trackpad mode"),
                        checked = mobile.showMouseButtons,
                        onCheckedChange = { on ->
                            engine.updateMobilePrefs { it.copy(showMouseButtons = on) }
                        },
                    )
                    WindowDropdownPreference(
                        title = L10n.tr("自动隐藏工具栏", "Auto-hide toolbar"),
                        summary = L10n.tr("收起后屏幕边上留一个小标签，点它就回来", "Leaves a small edge tab to bring it back"),
                        items = ToolbarHiding.entries.map { it.label },
                        selectedIndex = ToolbarHiding.entries.indexOf(mobile.toolbarHiding).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateMobilePrefs { it.copy(toolbarHiding = ToolbarHiding.entries[idx]) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("自然滚轮方向", "Natural scrolling"),
                        summary = L10n.tr("双指滑动方向与手机列表滚动方向一致", "Matches list scrolling direction with two fingers"),
                        checked = mobile.naturalScroll,
                        onCheckedChange = { on ->
                            engine.updateMobilePrefs { it.copy(naturalScroll = on) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("触觉反馈", "Haptics"),
                        summary = L10n.tr("长按右键或拖拽触发轻微震动反馈", "Subtle vibration on right-click or drag"),
                        checked = mobile.hapticFeedback,
                        onCheckedChange = { on ->
                            engine.updateMobilePrefs { it.copy(hapticFeedback = on) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("会话期间屏幕常亮", "Keep screen awake"),
                        summary = L10n.tr("防止远程桌面查看期间自动熄屏断流", "Prevents screen timeout during sessions"),
                        checked = mobile.keepScreenOn,
                        onCheckedChange = { on ->
                            engine.updateMobilePrefs { it.copy(keepScreenOn = on) }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        item(key = "appearance_section") {
            SettingsCenteredGroup {
                SmallTitle(text = L10n.tr("外观与界面", "Appearance"))
                Card(modifier = Modifier.fillMaxWidth()) {
                    WindowDropdownPreference(
                        title = L10n.tr("主题外观", "Theme"),
                        items = Appearance.entries.map { it.label },
                        selectedIndex = Appearance.entries.indexOf(appearance).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateUiConfig { it.copy(appearance = Appearance.entries[idx]) }
                        },
                    )
                    val language = uiState.config.ui.language
                    WindowDropdownPreference(
                        title = L10n.tr("语言 / Language", "Language"),
                        items = AppLanguage.entries.map { it.label },
                        selectedIndex = AppLanguage.entries.indexOf(language).coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            engine.updateUiConfig { it.copy(language = AppLanguage.entries[idx]) }
                        },
                    )
                    SwitchPreference(
                        title = L10n.tr("会话中显示统计浮窗", "Show stats during session"),
                        checked = settings.showStats,
                        onCheckedChange = { on ->
                            engine.updateSettings { it.copy(showStats = on) }
                        },
                    )
                    BasicComponent(
                        title = L10n.tr("隐私屏图片", "Privacy screen image"),
                        summary = if (uiState.hasPrivacyImage) {
                            L10n.tr("已设置自定义图片，开启隐私屏时将在对方电脑显示（点此更换）", "Custom image set; shown when Privacy Screen is on (tap to change)")
                        } else {
                            L10n.tr("默认黑屏，开启隐私屏时在对方电脑显示（点此选图）", "Black by default; tap to choose an image")
                        },
                        onClick = {
                            engine.clearPrivacyImageMessage()
                            privacyImagePicker.launch("image/*")
                        },
                    )
                    if (uiState.hasPrivacyImage) {
                        BasicComponent(
                            title = L10n.tr("恢复隐私屏黑屏", "Reset privacy screen to black"),
                            onClick = { engine.clearPrivacyImage() },
                        )
                    }
                    uiState.privacyImageMessage?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCenteredGroup(content: @Composable () -> Unit) {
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
