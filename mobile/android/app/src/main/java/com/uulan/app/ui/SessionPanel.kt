package com.uulan.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uulan.app.core.ActiveSessionState
import com.uulan.app.core.MainUiState
import com.uulan.app.core.SessionEngine
import com.uulan.app.core.UulanNative
import com.uulan.app.input.DisplaySwitcher
import com.uulan.app.model.CodecPref
import com.uulan.app.model.FPS_CHOICES
import com.uulan.app.model.L10n
import com.uulan.app.model.Quality
import com.uulan.app.model.Resolution
import com.uulan.app.model.StreamSettings
import com.uulan.app.model.ToolbarHiding
import com.uulan.app.model.TouchMode
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

/** A page of the panel. Each opens over the one before, in the same place: the panel never grows
 *  sideways over the picture. */
private enum class PanelPage {
    Display,
    SuperScreen,
    Codec,
    MaxResolution,
    Security,
    Input,
    More,
    Files,
    Network,
    Toolbar;

    val title: String
        get() = when (this) {
            Display -> L10n.tr("显示", "Display")
            SuperScreen -> L10n.tr("超级屏", "Super Screen")
            Codec -> L10n.tr("编码", "Codec")
            MaxResolution -> L10n.tr("传输分辨率上限", "Max resolution")
            Security -> L10n.tr("安全", "Security")
            Input -> L10n.tr("鼠标与键盘", "Mouse & Keyboard")
            More -> L10n.tr("更多", "More")
            Files -> L10n.tr("文件传输", "File transfer")
            Network -> L10n.tr("网络状态", "Network")
            Toolbar -> L10n.tr("自动隐藏工具栏", "Auto-hide toolbar")
        }
}

/** What the panel asks of the session screen. */
class PanelActions(
    val close: () -> Unit,
    val rotate: () -> Unit,
    /** null: this phone has no small windows. */
    val smallWindow: (() -> Unit)?,
    val fillScreen: () -> Unit,
    val showWhole: () -> Unit,
    val browseFiles: () -> Unit,
)

@Composable
fun SessionPanel(
    ui: MainUiState,
    session: ActiveSessionState,
    engine: SessionEngine,
    zoomed: Boolean,
    elapsedSeconds: Long,
    actions: PanelActions,
    modifier: Modifier = Modifier,
) {
    var path by remember { mutableStateOf(emptyList<PanelPage>()) }
    val go: (PanelPage) -> Unit = { path = path + it }
    val back = { path = path.dropLast(1) }
    BackHandler(enabled = path.isNotEmpty(), onBack = back)

    val pages = PanelPages(ui, session, engine, go)
    AnimatedContent(
        targetState = path,
        transitionSpec = {
            val from = if (targetState.size > initialState.size) 1 else -1
            (slideInHorizontally(tween(200)) { it * from } + fadeIn(tween(200))) togetherWith fadeOut(tween(120))
        },
        label = "panel page",
        modifier = modifier.clipToBounds(),
    ) { shown ->
        val page = shown.lastOrNull()
        Column(Modifier.fillMaxSize()) {
            if (page == null) StatusLine(session) { go(PanelPage.Security) } else PageHeader(page.title, back)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (page == null) Tiles(session, engine, zoomed, actions)
                Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    with(pages) {
                        when (page) {
                            null -> Root()
                            PanelPage.Display -> Display()
                            PanelPage.SuperScreen -> SuperScreens()
                            PanelPage.Codec -> Codec()
                            PanelPage.MaxResolution -> MaxResolution()
                            PanelPage.Security -> Security()
                            PanelPage.Input -> Input()
                            PanelPage.More -> More()
                            PanelPage.Files -> Files(actions)
                            PanelPage.Network -> Network(elapsedSeconds)
                            PanelPage.Toolbar -> Toolbar()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
        Text(
            title,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Box(
            Modifier.align(Alignment.CenterStart).size(48.dp)
                .clickable(onClickLabel = L10n.tr("返回", "Back"), role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            SessionIcon(SessionIcons.Back, Color.White, 22.dp, label = L10n.tr("返回", "Back"))
        }
    }
}

/** Whether whoever is at the other computer can see what is done there, and the way to change it. */
@Composable
private fun StatusLine(session: ActiveSessionState, onClick: () -> Unit) {
    val safe = session.privacyOn || session.displaysOff
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).height(38.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SessionIcon(
            if (safe) SessionIcons.ShieldOk else SessionIcons.ShieldAlert,
            if (safe) PanelStyle.Good else PanelStyle.Warning,
            17.dp,
        )
        Text(
            when {
                session.privacyOn -> L10n.tr("隐私屏已开启，对方屏幕看不到操作", "Privacy Screen is on; remote screen is hidden")
                session.displaysOff -> L10n.tr("对方屏幕已熄灭", "Remote display is off")
                else -> L10n.tr("对方屏幕能看到你的操作", "Remote screen is visible")
            },
            color = Color(0xD9FFFFFF),
            fontSize = 12.sp,
            maxLines = 1,
        )
        SessionIcon(SessionIcons.Next, Color(0x73FFFFFF), 12.dp)
    }
}

@Composable
private fun Tiles(session: ActiveSessionState, engine: SessionEngine, zoomed: Boolean, actions: PanelActions) {
    val ready = !session.reconnecting
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanelTile(SessionIcons.Power, L10n.tr("退出远控", "Disconnect"), tint = PanelStyle.Danger) {
            actions.close()
            engine.disconnect()
        }
        PanelTile(SessionIcons.Rotate, L10n.tr("旋转屏幕", "Rotate"), onClick = actions.rotate)
        val audio = session.settings.audio
        PanelTile(if (audio) SessionIcons.Sound else SessionIcons.SoundOff, L10n.tr("声音", "Audio"), active = audio, enabled = ready) {
            engine.reconnectWith(newSettings = session.settings.copy(audio = !audio))
        }
        PanelTile(SessionIcons.Eye, L10n.tr("仅观看", "View only"), active = session.viewOnly) { engine.toggleViewOnly() }
        actions.smallWindow?.let { PanelTile(SessionIcons.SmallWindow, L10n.tr("小窗", "PiP"), onClick = it) }
        if (zoomed) {
            PanelTile(SessionIcons.Shrink, L10n.tr("完整显示", "Fit"), onClick = actions.showWhole)
        } else {
            PanelTile(SessionIcons.Expand, L10n.tr("铺满屏幕", "Fill"), onClick = actions.fillScreen)
        }
        PanelTile(SessionIcons.Refresh, L10n.tr("刷新画面", "Refresh")) { engine.requestKeyframe(false) }
    }
}

private class PanelPages(
    val ui: MainUiState,
    val session: ActiveSessionState,
    val engine: SessionEngine,
    val go: (PanelPage) -> Unit,
) {
    val settings = session.settings
    val info = session.info
    val prefs = ui.mobilePrefs
    val ready = !session.reconnecting

    private fun change(next: StreamSettings) {
        if (next != settings) engine.reconnectWith(newSettings = next)
    }

    @Composable
    fun Root() {
        PanelHeading(L10n.tr("操作", "Controls"))
        PanelCard {
            PanelToggle(L10n.tr("游戏模式", "Game Mode"), session.gameMode, L10n.tr("指针锁在对方画面里，适合转视角的游戏", "Locks pointer for camera-look games"), ready) { engine.toggleGameMode() }
        }
        PanelCard {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelSegments(TouchMode.entries.map { Segment(it, it.label) }, prefs.touchMode) { m ->
                    engine.updateMobilePrefs { it.copy(touchMode = m) }
                }
                PanelNote(prefs.touchMode.note, Modifier.padding(horizontal = 4.dp))
            }
            if (prefs.touchMode == TouchMode.Trackpad) {
                PanelToggle(L10n.tr("显示鼠标按键", "Show mouse buttons"), prefs.showMouseButtons) {
                    engine.updateMobilePrefs { it.copy(showMouseButtons = !it.showMouseButtons) }
                }
            }
        }
        PanelCard {
            for (p in listOf(PanelPage.Display, PanelPage.Security, PanelPage.Input, PanelPage.More)) {
                PanelRow(p.title) { go(p) }
            }
        }
    }

    // ---- 显示 ----

    /** For the picture as it is sent now: a phone's is far smaller than the host's screen. */
    private fun mbps(q: Quality): Int =
        (settings.copy(quality = q).bitrateKbps(session.streamWidth, session.streamHeight) / 1000.0).roundToInt()

    @Composable
    fun Display() {
        val custom = settings.quality == Quality.Custom
        PanelHeading(L10n.tr("帧率与画质", "Frame rate & Quality"))
        PanelCard {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PanelSegments(FPS_CHOICES.map { Segment(it, L10n.tr("${it}帧", "${it}")) }, settings.fps, ready) {
                    change(settings.copy(fps = it))
                }
                PanelSegments(listOf(Segment(false, L10n.tr("预设画质", "Preset")), Segment(true, L10n.tr("自定义码率", "Custom"))), custom, ready) {
                    change(settings.copy(quality = if (it) Quality.Custom else Quality.Ultra))
                }
                if (!custom) {
                    PanelSegments(
                        Quality.entries.filter { it != Quality.Custom }.map { Segment(it, it.label, "${mbps(it)}M") },
                        settings.quality,
                        ready,
                    ) { change(settings.copy(quality = it)) }
                }
            }
            if (custom) {
                PanelSlider(
                    L10n.tr("码率上限", "Bitrate limit"), settings.customMbps.toFloat(), 2f..400f, 2f, { "${it.roundToInt()} Mbit/s" }, ready,
                ) { change(settings.copy(customMbps = it.roundToInt())) }
            }
            val mbMin = (mbps(settings.quality) * 60 / 8.0).roundToInt()
            PanelNote(
                L10n.tr(
                    "用流量时最多约 $mbMin MB/分钟，画面不动时少得多",
                    "Up to ~$mbMin MB/min on continuous motion; much less when idle",
                ),
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            )
        }

        val superScreens = info.can(UulanNative.CAP_SUPER_SCREEN) && engine.superScreens(info.hostOs).isNotEmpty()
        if (info.displays.isNotEmpty()) {
            PanelHeading(L10n.tr("多显示屏管理", "Displays"))
            PanelCard {
                info.displays.forEachIndexed { i, d ->
                    PanelChoice(
                        d.displayLabel(i),
                        chosen = d.id == info.displayId,
                        detail = "${d.width}×${d.height}${if (d.main) L10n.tr(" · 主屏", " · Primary") else ""}",
                        enabled = ready,
                    ) { if (d.id != info.displayId) engine.reconnectWith(newDisplayId = d.id) }
                }
                if (superScreens) {
                    PanelRow(L10n.tr("超级屏", "Super Screen"), if (session.superScreen >= 0) L10n.tr("已开启", "On") else L10n.tr("关闭", "Off")) { go(PanelPage.SuperScreen) }
                }
            }
        }

        val decodes444 = ui.codecSummary?.hevc444Available == true
        val can444 = decodes444 && settings.codec != CodecPref.H264
        PanelHeading(L10n.tr("画面", "Video"))
        PanelCard {
            PanelRow(L10n.tr("传输分辨率上限", "Max resolution"), settings.maxResolution.label.substringBefore('（').substringBefore(" (")) { go(PanelPage.MaxResolution) }
            PanelRow(L10n.tr("编码", "Codec"), settings.codec.label) { go(PanelPage.Codec) }
            PanelToggle(
                L10n.tr("4:4:4 清晰文字", "4:4:4 Clear Text"),
                can444 && settings.chroma444,
                when {
                    !decodes444 -> L10n.tr("这台设备不能硬件解码", "No HW decode on this device")
                    settings.codec == CodecPref.H264 -> L10n.tr("要用 HEVC 编码", "Requires HEVC")
                    else -> L10n.tr("小字和彩色文字更清楚，码率更高", "Sharper small & colored text; higher bitrate")
                },
                ready && can444,
            ) { change(settings.copy(chroma444 = !settings.chroma444)) }
            PanelToggle(L10n.tr("光标画进视频", "Render cursor in video"), settings.cursorInVideo, enabled = ready) {
                change(settings.copy(cursorInVideo = !settings.cursorInVideo))
            }
        }
        PanelNote(
            L10n.tr(
                "画面按手机屏幕的大小传，放大后自动换成更清楚的一档，不用手动调分辨率。",
                "Video scales to device size automatically and sharpens when zoomed in.",
            ),
            Modifier.padding(horizontal = 4.dp),
        )
    }

    @Composable
    fun SuperScreens() {
        PanelNote(
            L10n.tr(
                "对方的窗口集中到一块选定大小的虚拟显示器上，实体显示器不出画面。再点一次恢复。",
                "Moves remote windows onto a virtual display and blanks physical screens. Tap again to restore.",
            ),
            Modifier.padding(horizontal = 4.dp),
        )
        PanelCard {
            engine.superScreens(info.hostOs).forEach { (index, label) ->
                PanelChoice(label, chosen = session.superScreen == index) { engine.pickSuperScreen(index) }
            }
        }
    }

    @Composable
    fun Codec() {
        val hevc = ui.codecSummary?.hevcAvailable != false
        PanelCard {
            CodecPref.entries.filter { it != CodecPref.Hevc || hevc }.forEach { c ->
                PanelChoice(
                    c.label,
                    chosen = c == settings.codec,
                    detail = if (c == CodecPref.Auto) L10n.tr("两边都支持时用 HEVC", "Uses HEVC when supported") else null,
                    enabled = ready,
                ) { change(settings.copy(codec = c)) }
            }
        }
    }

    @Composable
    fun MaxResolution() {
        PanelCard {
            Resolution.entries.forEach { r ->
                PanelChoice(r.label, chosen = r == settings.maxResolution, enabled = ready) {
                    change(settings.copy(maxResolution = r))
                }
            }
        }
        PanelNote(
            L10n.tr("一般不用限制。对方显卡编码太慢、帧率上不去时再选低一档。", "Usually no limit is needed. Lower only if the remote encoder struggles."),
            Modifier.padding(horizontal = 4.dp),
        )
    }

    // ---- 安全 ----

    @Composable
    fun Security() {
        val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) engine.setPrivacyImageFromUri(uri)
        }
        val cover = info.can(UulanNative.CAP_PRIVACY_COVER)
        val dark = info.can(UulanNative.CAP_PRIVACY_DISPLAYS_OFF)
        if (cover || dark) {
            PanelCard {
                if (cover) {
                    PanelToggle(L10n.tr("隐私屏", "Privacy Screen"), session.privacyOn, L10n.tr("对方屏幕盖黑，这边照常看到桌面", "Covers the remote screen while you keep viewing"), session.privacySupported) {
                        engine.togglePrivacy()
                    }
                }
                if (dark) {
                    PanelToggle(L10n.tr("熄屏", "Display Off"), session.displaysOff, L10n.tr("对方的显示器不出画面，断开后自动恢复", "Turns off remote physical displays; restores on disconnect"), session.privacySupported) {
                        engine.toggleDisplaysOff()
                    }
                }
            }
        }
        if (!session.privacySupported || !(cover || dark)) {
            PanelNote(L10n.tr("对方系统不支持隐私屏", "Privacy Screen is not supported on remote OS"), Modifier.padding(horizontal = 4.dp))
        }
        if (info.can(UulanNative.CAP_PRIVACY_IMAGE)) {
            PanelCard {
                PanelRow(L10n.tr("隐私屏图片", "Privacy screen image"), if (ui.hasPrivacyImage) L10n.tr("更换", "Change") else L10n.tr("选择图片", "Choose"), goesOn = false) {
                    pickImage.launch("image/*")
                }
                if (ui.hasPrivacyImage) {
                    PanelRow(L10n.tr("恢复黑屏", "Reset to black"), goesOn = false, tint = PanelStyle.Warning) { engine.clearPrivacyImage() }
                }
            }
        }
    }

    // ---- 鼠标与键盘 ----

    @Composable
    fun Input() {
        PanelHeading(L10n.tr("鼠标", "Mouse"))
        PanelCard {
            PanelSlider(L10n.tr("指针速度", "Pointer speed"), prefs.sensitivity, 0.25f..2.5f, 0.05f, { "${String.format("%.2f", it)}×" }) { v ->
                engine.updateMobilePrefs { it.copy(sensitivity = v) }
            }
            PanelToggle(L10n.tr("自然滚动", "Natural scrolling"), prefs.naturalScroll, L10n.tr("双指滑动时，画面跟着手指走", "Content follows fingers when scrolling")) {
                engine.updateMobilePrefs { it.copy(naturalScroll = !it.naturalScroll) }
            }
            PanelToggle(L10n.tr("震动反馈", "Haptics"), prefs.hapticFeedback) {
                engine.updateMobilePrefs { it.copy(hapticFeedback = !it.hapticFeedback) }
            }
        }
        PanelHeading(L10n.tr("键盘", "Keyboard"))
        PanelCard {
            // For a real keyboard on this phone or tablet, whose keys are a PC's.
            if (info.hostOs == UulanNative.OS_MAC) {
                PanelToggle(L10n.tr("Ctrl 与 ⌘ 互换", "Swap Ctrl and ⌘"), settings.swapCtrlCmd) { engine.toggleSwapCtrlCmd() }
            }
            PanelRow(L10n.tr("释放所有按键", "Release all keys"), goesOn = false) {
                engine.releaseAllInput()
                engine.showNotice(L10n.tr("已释放所有按键", "All keys released"))
            }
        }
    }

    // ---- 更多 ----

    @Composable
    fun More() {
        PanelCard {
            PanelRow(PanelPage.Files.title) { go(PanelPage.Files) }
            PanelRow(PanelPage.Network.title, "${session.stats.rttMs} ms") { go(PanelPage.Network) }
            PanelRow(PanelPage.Toolbar.title, prefs.toolbarHiding.label) { go(PanelPage.Toolbar) }
        }
        PanelCard {
            PanelToggle(L10n.tr("剪贴板同步", "Clipboard sync"), settings.clipboard, enabled = ready) {
                change(settings.copy(clipboard = !settings.clipboard))
            }
            PanelToggle(L10n.tr("保持屏幕常亮", "Keep screen awake"), prefs.keepScreenOn) {
                engine.updateMobilePrefs { it.copy(keepScreenOn = !it.keepScreenOn) }
            }
        }
    }

    @Composable
    fun Files(actions: PanelActions) {
        val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                actions.close()
                engine.sendUris(uris)
            }
        }
        PanelCard {
            PanelRow(L10n.tr("发送文件…", "Send files…"), goesOn = false) { pickFiles.launch(arrayOf("*/*")) }
            PanelRow(L10n.tr("从对方下载…", "Download from remote…"), goesOn = false) {
                actions.close()
                actions.browseFiles()
            }
            if (info.can(UulanNative.CAP_FILE_PULL)) {
                PanelRow(L10n.tr("接收对方复制的文件", "Receive copied files"), goesOn = false) { engine.pullRemoteClipboardFiles() }
            }
        }
        if (session.transfers.isNotEmpty()) {
            PanelCard {
                PanelRow(L10n.tr("取消所有传输", "Cancel all transfers"), goesOn = false, tint = PanelStyle.Danger) { engine.cancelAllTransfers() }
            }
        }
    }

    @Composable
    fun Network(elapsedSeconds: Long) {
        val s = session.stats
        PanelCard {
            Fact(L10n.tr("往返延迟", "RTT"), "${s.rttMs} ms")
            Fact(L10n.tr("画面", "Video"), "${s.width}×${s.height}")
            Fact(L10n.tr("帧率", "FPS"), L10n.tr("${s.fps} 帧", "${s.fps} fps"))
            Fact(L10n.tr("码率", "Bitrate"), "${String.format("%.1f", s.mbps)} Mbit/s")
            Fact(L10n.tr("编码", "Codec"), s.codecLabel)
            if (s.decodeMs > 0.0) Fact(L10n.tr("解码", "Decode"), "${String.format("%.1f", s.decodeMs)} ms")
            Fact(L10n.tr("对方", "Host"), info.hostName.ifBlank { session.host })
            Fact(L10n.tr("已连接", "Duration"), DisplaySwitcher.formatDuration(elapsedSeconds))
        }
        PanelCard {
            PanelToggle(L10n.tr("在画面旁显示统计", "Show stats beside video"), settings.showStats) { engine.toggleShowStats() }
        }
    }

    @Composable
    private fun Fact(name: String, value: String) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(name, color = Color.White, fontSize = 13.5.sp)
            Text(
                value,
                color = PanelStyle.Secondary,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }

    @Composable
    fun Toolbar() {
        PanelCard {
            ToolbarHiding.entries.forEach { h ->
                PanelChoice(h.label, chosen = h == prefs.toolbarHiding) {
                    engine.updateMobilePrefs { it.copy(toolbarHiding = h) }
                }
            }
        }
        PanelNote(
            L10n.tr("收起后屏幕边上留一个小标签，点它工具栏就回来，几秒不用再自己收起。", "Leaves a small edge tab when hidden; tap it to show the toolbar briefly."),
            Modifier.padding(horizontal = 4.dp),
        )
    }
}
