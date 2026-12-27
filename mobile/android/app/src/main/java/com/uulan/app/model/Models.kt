package com.uulan.app.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** 传输分辨率上限：默认不限制，按被控端屏幕的原尺寸（不超过手机画面）传。 */
enum class Resolution(
    val id: String,
    val reqWidth: Int,
    val reqHeight: Int,
) {
    Native("Native", 0, 0),
    R2160("R2160", 3840, 2160),
    R1944("R1944", 3456, 1944),
    R1800("R1800", 3200, 1800),
    R1440("R1440", 2560, 1440),
    R1080("R1080", 1920, 1080),
    R720("R720", 1280, 720);

    val label: String
        get() = when (this) {
            Native -> L10n.tr("不限制", "No limit")
            R2160 -> L10n.tr("最高 4K（3840×2160）", "Up to 4K (3840×2160)")
            R1944 -> L10n.tr("最高 1944p（3456×1944）", "Up to 1944p (3456×1944)")
            R1800 -> L10n.tr("最高 1800p（3200×1800）", "Up to 1800p (3200×1800)")
            R1440 -> L10n.tr("最高 2K（2560×1440）", "Up to 2K (2560×1440)")
            R1080 -> L10n.tr("最高 1080p（1920×1080）", "Up to 1080p (1920×1080)")
            R720 -> L10n.tr("最高 720p（1280×720）", "Up to 720p (1280×720)")
        }

    fun estimate(nativeWidth: Int, nativeHeight: Int): Pair<Int, Int> {
        val nw = if (nativeWidth > 0) nativeWidth else 2560
        val nh = if (nativeHeight > 0) nativeHeight else 1440
        if (reqWidth == 0) return nw to nh
        val scale = minOf(reqWidth.toDouble() / nw, reqHeight.toDouble() / nh, 1.0)
        return (nw * scale).roundToInt() to (nh * scale).roundToInt()
    }

    companion object {
        fun fromId(id: String?): Resolution = entries.firstOrNull { it.id == id } ?: Native
    }
}

/** 画质：只管压缩程度（码率），不改变画面大小。 */
enum class Quality(val id: String, val bpp: Double) {
    Smooth("Smooth", 0.04),
    High("High", 0.08),
    Ultra("Ultra", 0.15),
    Original("Original", 0.30),
    Custom("Custom", 0.30);

    val label: String
        get() = when (this) {
            Smooth -> L10n.tr("流畅", "Smooth")
            High -> L10n.tr("高清", "High")
            Ultra -> L10n.tr("超清", "Ultra")
            Original -> L10n.tr("原画", "Original")
            Custom -> L10n.tr("自定义", "Custom")
        }

    companion object {
        fun fromId(id: String?): Quality = entries.firstOrNull { it.id == id } ?: Ultra
    }
}

enum class CodecPref(val id: String) {
    Auto("Auto"),
    H264("H264"),
    Hevc("Hevc");

    val label: String
        get() = when (this) {
            Auto -> L10n.tr("自动", "Auto")
            H264 -> "H.264"
            Hevc -> "HEVC (H.265)"
        }

    companion object {
        fun fromId(id: String?): CodecPref = entries.firstOrNull { it.id == id } ?: Auto
    }
}

enum class Appearance(val id: String) {
    System("System"),
    Light("Light"),
    Dark("Dark");

    val label: String
        get() = when (this) {
            System -> L10n.tr("跟随系统", "System")
            Light -> L10n.tr("浅色", "Light")
            Dark -> L10n.tr("深色", "Dark")
        }

    companion object {
        fun fromId(id: String?): Appearance = entries.firstOrNull { it.id == id } ?: System
    }
}

enum class TouchMode(val id: String) {
    Direct("direct"),
    Trackpad("trackpad");

    val label: String
        get() = when (this) {
            Direct -> L10n.tr("屏幕触控", "Direct Touch")
            Trackpad -> L10n.tr("鼠标指针", "Trackpad")
        }

    val note: String
        get() = when (this) {
            Direct -> L10n.tr(
                "点哪里就是哪里：轻点左键，长按右键，按住拖动，双指滑动滚动",
                "Tap to click, long-press to right-click, drag to move, two fingers to scroll",
            )
            Trackpad -> L10n.tr(
                "屏幕当触控板：单指移动指针，轻点左键，双指轻点右键，长按后拖动，双指滑动滚动",
                "Drag to move cursor, tap to click, two-finger tap to right-click, two-finger drag to scroll",
            )
        }

    companion object {
        fun fromId(id: String?): TouchMode = entries.firstOrNull { it.id == id } ?: Trackpad
    }
}

/** 自动隐藏工具栏: when the session's quick rail folds into a small tab on the edge. */
enum class ToolbarHiding(val id: String) {
    Never("never"),
    InGameMode("in_game_mode"),
    Always("always");

    val label: String
        get() = when (this) {
            Never -> L10n.tr("始终显示", "Always visible")
            InGameMode -> L10n.tr("游戏模式时隐藏", "Hide in Game Mode")
            Always -> L10n.tr("一直收起", "Auto-hide")
        }

    companion object {
        fun fromId(id: String?): ToolbarHiding? = entries.firstOrNull { it.id == id }
    }
}

val FPS_CHOICES = listOf(30, 60, 90, 120, 144)

data class ConnectionPreset(
    val id: String,
    val name: String,
    val summary: String,
    val fps: Int,
    val quality: Quality,
    val codec: CodecPref,
    val chroma444: Boolean,
) {
    companion object {
        val ALL: List<ConnectionPreset>
            get() = listOf(
                ConnectionPreset(
                    id = "balanced",
                    name = L10n.tr("超清 120fps", "Ultra 120fps"),
                    summary = L10n.tr("日常推荐，兼顾清晰度与低延迟", "Recommended balance of clarity and low latency"),
                    fps = 120,
                    quality = Quality.Ultra,
                    codec = CodecPref.Auto,
                    chroma444 = false,
                ),
                ConnectionPreset(
                    id = "hevc_hq",
                    name = L10n.tr("原画 60fps", "Original 60fps"),
                    summary = L10n.tr("压缩最少，使用 HEVC 硬件解码", "Minimal compression with HEVC hardware decode"),
                    fps = 60,
                    quality = Quality.Original,
                    codec = CodecPref.Hevc,
                    chroma444 = false,
                ),
                ConnectionPreset(
                    id = "low_data",
                    name = L10n.tr("省流 60fps", "Data Saver 60fps"),
                    summary = L10n.tr("压缩较多、码率低，适合弱网 Wi-Fi", "Lower bitrate for weak Wi-Fi"),
                    fps = 60,
                    quality = Quality.Smooth,
                    codec = CodecPref.Auto,
                    chroma444 = false,
                ),
                ConnectionPreset(
                    id = "gaming_144",
                    name = L10n.tr("原画 144fps", "Original 144fps"),
                    summary = L10n.tr("最高帧率与原画码率", "Highest frame rate and Original bitrate"),
                    fps = 144,
                    quality = Quality.Original,
                    codec = CodecPref.Auto,
                    chroma444 = false,
                ),
                ConnectionPreset(
                    id = "crisp_444",
                    name = L10n.tr("4:4:4 清晰文字", "4:4:4 Clear Text"),
                    summary = L10n.tr("90 fps · 原画 · HEVC 4:4:4（办公/代码）", "90 fps · Original · HEVC 4:4:4 (Office/Code)"),
                    fps = 90,
                    quality = Quality.Original,
                    codec = CodecPref.Auto,
                    chroma444 = true,
                ),
            )

        fun matching(settings: StreamSettings, hevc444Available: Boolean): ConnectionPreset? =
            ALL.firstOrNull { p ->
                val expected444 = hevc444Available && p.chroma444
                settings.fps == p.fps &&
                    settings.quality == p.quality &&
                    settings.codec == p.codec &&
                    settings.chroma444 == expected444
            }
    }
}

data class StreamSettings(
    val maxResolution: Resolution = Resolution.Native,
    val fps: Int = 120,
    val quality: Quality = Quality.Ultra,
    val customMbps: Int = 80,
    val codec: CodecPref = CodecPref.Auto,
    val chroma444: Boolean = false,
    val audio: Boolean = true,
    val clipboard: Boolean = true,
    val cursorInVideo: Boolean = false,
    val swapCtrlCmd: Boolean = true,
    val showStats: Boolean = true,
    val showToolbar: Boolean = true,
    val edgePos: Float = 0.5f,
    /** 当副屏时：字多大（SecondScreenLabels.textSizes 的 id），以及能不能在副屏上操作主电脑。 */
    val secondScreenText: String = "normal",
    val secondScreenInput: Boolean = false,
) {
    /** 画质名加上在这块屏幕上大约要的码率，如「超清（约 149 Mbit/s）」；不知道屏幕大小时只有名字。 */
    fun qualityLabel(q: Quality, nativeWidth: Int = 0, nativeHeight: Int = 0): String = when {
        q == Quality.Custom -> L10n.tr("自定义（$customMbps Mbit/s）", "Custom ($customMbps Mbit/s)")
        nativeWidth <= 0 || nativeHeight <= 0 -> q.label
        else -> {
            val mbps = (copy(quality = q).bitrateKbps(nativeWidth, nativeHeight) / 1000.0).roundToInt()
            L10n.tr("${q.label}（约 $mbps Mbit/s）", "${q.label} (~$mbps Mbit/s)")
        }
    }

    fun bitrateKbps(nativeWidth: Int = 2560, nativeHeight: Int = 1440): Int {
        if (quality == Quality.Custom) {
            return customMbps.coerceIn(2, 400) * 1000
        }
        val (w, h) = maxResolution.estimate(nativeWidth, nativeHeight)
        val px = w.toDouble() * h.toDouble() * fps.toDouble()
        return (px * quality.bpp / 1000.0).toInt().coerceIn(3_000, 400_000)
    }

    /** 一定要 HEVC 的情形。「自动」在更小的画面上也优先 HEVC，但由被控端定（prefer_hevc）。 */
    fun useHevc(nativeWidth: Int = 2560, nativeHeight: Int = 1440, hevcAvailable: Boolean): Boolean = when (codec) {
        CodecPref.H264 -> false
        CodecPref.Hevc -> true
        CodecPref.Auto -> {
            // 不知道对方屏幕多大时按 4K 选：HEVC 大小都行，H.264 编 4K 太慢。
            val known = nativeWidth > 0 && nativeHeight > 0
            val (w, h) = maxResolution.estimate(if (known) nativeWidth else 3840, if (known) nativeHeight else 2160)
            hevcAvailable && (chroma444 || w.toLong() * h.toLong() > 2560L * 1600L)
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        // 新名字：以前存的 resolution 默认是 2K，分不清是不是自己选的，不再沿用。
        put("max_resolution", maxResolution.id)
        put("fps", fps)
        put("quality", quality.id)
        put("custom_mbps", customMbps.coerceIn(2, 400))
        put("codec", codec.id)
        put("chroma_444", chroma444)
        put("audio", audio)
        put("clipboard", clipboard)
        put("cursor_in_video", cursorInVideo)
        put("swap_ctrl_cmd", swapCtrlCmd)
        put("fullscreen", false)
        put("vsync", false)
        put("show_stats", showStats)
        put("show_toolbar", showToolbar)
        put("edge_pos", edgePos.toDouble())
        put("second_screen_text", secondScreenText)
        put("second_screen_input", secondScreenInput)
    }

    fun toConnectParamsJson(
        host: String,
        port: Int,
        password: String,
        displayId: Int,
        nativeWidth: Int,
        nativeHeight: Int,
        hevcAvailable: Boolean,
        viewportW: Int = 0,
        viewportH: Int = 0,
        cursorInVideoOverride: Boolean? = null,
    ): String {
        return JSONObject().apply {
            put("host", host)
            put("port", port)
            put("password", password)
            put("width", maxResolution.reqWidth)
            put("height", maxResolution.reqHeight)
            put("fps", fps)
            put("kbps", bitrateKbps(nativeWidth, nativeHeight))
            put("hevc", useHevc(nativeWidth, nativeHeight, hevcAvailable))
            put("prefer_hevc", codec == CodecPref.Auto && hevcAvailable)
            put("audio", audio)
            put("clipboard", clipboard)
            put("chroma_444", chroma444)
            put("display_id", displayId)
            put("cursor_in_video", cursorInVideoOverride ?: cursorInVideo)
            put("swap_ctrl_cmd", swapCtrlCmd)
            put("viewport_w", viewportW)
            put("viewport_h", viewportH)
        }.toString()
    }

    companion object {
        fun fromJson(obj: JSONObject?): StreamSettings {
            if (obj == null) return StreamSettings()
            return StreamSettings(
                maxResolution = Resolution.fromId(obj.optString("max_resolution")),
                fps = obj.optInt("fps", 120).let { if (it in FPS_CHOICES) it else 120 },
                quality = Quality.fromId(obj.optString("quality")),
                customMbps = obj.optInt("custom_mbps", 80).coerceIn(2, 400),
                codec = CodecPref.fromId(obj.optString("codec")),
                chroma444 = obj.optBoolean("chroma_444", false),
                audio = obj.optBoolean("audio", true),
                clipboard = obj.optBoolean("clipboard", true),
                cursorInVideo = obj.optBoolean("cursor_in_video", false),
                swapCtrlCmd = obj.optBoolean("swap_ctrl_cmd", true),
                showStats = obj.optBoolean("show_stats", true),
                showToolbar = obj.optBoolean("show_toolbar", true),
                edgePos = obj.optDouble("edge_pos", 0.5).toFloat().coerceIn(0f, 1f),
                secondScreenText = obj.optString("second_screen_text", "normal"),
                secondScreenInput = obj.optBoolean("second_screen_input", false),
            )
        }
    }
}

data class SavedHost(
    val addr: String,
    val port: Int = DEFAULT_PORT,
    val name: String = "",
    val password: String = "",
    val displayId: Int = 0,
    val lastUsed: Long = 0L,
    val os: Int? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("addr", addr)
        put("port", port)
        put("name", name)
        put("password", password)
        put("display_id", displayId)
        put("last_used", lastUsed)
        if (os != null) put("os", os) else put("os", JSONObject.NULL)
    }

    companion object {
        const val DEFAULT_PORT = 47800

        fun fromJson(obj: JSONObject): SavedHost = SavedHost(
            addr = obj.optString("addr"),
            port = obj.optInt("port", DEFAULT_PORT).let { if (it in 1..65535) it else DEFAULT_PORT },
            name = obj.optString("name"),
            password = obj.optString("password"),
            displayId = obj.optInt("display_id", 0),
            lastUsed = obj.optLong("last_used", 0L),
            os = if (obj.isNull("os")) null else obj.optInt("os"),
        )
    }
}

data class UiConfig(
    val appearance: Appearance = Appearance.System,
    val language: AppLanguage = AppLanguage.System,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("close_to_tray", true)
        put("hide_during_session", true)
        put("appearance", appearance.id)
        put("language", language.id)
    }

    companion object {
        fun fromJson(obj: JSONObject?): UiConfig {
            if (obj == null) return UiConfig()
            return UiConfig(
                appearance = Appearance.fromId(obj.optString("appearance")),
                language = AppLanguage.fromId(obj.optString("language")),
            )
        }
    }
}

data class AppConfig(
    val settings: StreamSettings = StreamSettings(),
    val hosts: List<SavedHost> = emptyList(),
    val hostJson: JSONObject = JSONObject(),
    val ui: UiConfig = UiConfig(),
) {
    fun toJsonString(): String = JSONObject().apply {
        put("settings", settings.toJson())
        put("hosts", JSONArray().apply { hosts.forEach { put(it.toJson()) } })
        put("host", hostJson)
        put("ui", ui.toJson())
    }.toString()

    companion object {
        fun fromJsonString(raw: String): AppConfig {
            if (raw.isBlank()) return AppConfig()
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return AppConfig()
            val hostsArr = obj.optJSONArray("hosts")
            val hosts = buildList {
                if (hostsArr != null) {
                    for (i in 0 until hostsArr.length()) {
                        hostsArr.optJSONObject(i)?.let { add(SavedHost.fromJson(it)) }
                    }
                }
            }
            return AppConfig(
                settings = StreamSettings.fromJson(obj.optJSONObject("settings")),
                hosts = hosts,
                hostJson = obj.optJSONObject("host") ?: JSONObject(),
                ui = UiConfig.fromJson(obj.optJSONObject("ui")),
            )
        }
    }
}

data class DisplayInfo(
    val id: Int,
    val width: Int,
    val height: Int,
    val main: Boolean,
    val name: String,
) {
    fun displayLabel(index: Int): String {
        val trimmed = name.trim()
        val base = L10n.tr("显示屏 ${index + 1}", "Display ${index + 1}")
        if (trimmed.isEmpty()) return base
        val short = if (trimmed.length > 16) trimmed.take(15) + "…" else trimmed
        return "$base ($short)"
    }

    companion object {
        fun fromJson(obj: JSONObject): DisplayInfo = DisplayInfo(
            id = obj.optInt("id", 0),
            width = obj.optInt("width", 0),
            height = obj.optInt("height", 0),
            main = obj.optBoolean("main", false),
            name = obj.optString("name", ""),
        )

        fun listFromJson(arr: JSONArray?): List<DisplayInfo> {
            if (arr == null) return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(fromJson(it)) }
                }
            }
        }
    }
}

data class DiscoveredHost(
    val addr: String,
    val port: Int,
    val version: Int,
    val name: String,
    val os: Int,
    val via: String = "",
    val macVia: String = "",
    val displays: List<DisplayInfo> = emptyList(),
    /** 能不能给它当副屏："yes"、"no"（还差虚拟显示器）、"old"（那边的 uulan 太旧）。 */
    val secondScreen: String = "",
) {
    val osLabel: String get() = if (os == 1) "Windows" else "macOS"

    val primaryDisplaySize: Pair<Int, Int>?
        get() = (displays.firstOrNull { it.main } ?: displays.firstOrNull())
            ?.takeIf { it.width > 0 && it.height > 0 }
            ?.let { it.width to it.height }

    companion object {
        fun listFromJson(raw: String): List<DiscoveredHost> {
            if (raw.isBlank()) return emptyList()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DiscoveredHost(
                            addr = obj.optString("addr"),
                            port = obj.optInt("port", SavedHost.DEFAULT_PORT),
                            version = obj.optInt("version", 2),
                            name = obj.optString("name"),
                            os = obj.optInt("os", 0),
                            via = obj.optString("via", ""),
                            macVia = obj.optString("mac_via", ""),
                            displays = DisplayInfo.listFromJson(obj.optJSONArray("displays")),
                            secondScreen = obj.optString("second_screen", ""),
                        ),
                    )
                }
            }
        }
    }
}

data class SessionInfo(
    val token: Int,
    val udpPort: Int,
    val width: Int,
    val height: Int,
    val fps: Int,
    val kbps: Int,
    val hevc: Boolean,
    val chroma444: Boolean,
    val audio: Boolean,
    val clipboard: Boolean,
    val fileClip: Boolean,
    val fileClipBidir: Boolean,
    val fileBrowse: Boolean,
    /** The host draws its pointer into the video (granted F_CURSOR_IN_VIDEO): don't draw ours. */
    val cursorInVideo: Boolean,
    val telemetry: Boolean,
    val displayId: Int,
    val displays: List<DisplayInfo>,
    val hostName: String,
    val hostOs: Int,
    val peerIp: String,
    /** What the host can do (UulanNative.CAP_*); the shared Rust code fills it in for older hosts. */
    val caps: Int = 0,
) {
    fun can(cap: Int): Boolean = (caps and cap) != 0

    val codecLabel: String
        get() {
            val base = if (hevc) "HEVC" else "H.264"
            return if (chroma444) "$base 4:4:4" else base
        }

    companion object {
        fun fromJson(raw: String): SessionInfo? {
            if (raw.isBlank()) return null
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            return SessionInfo(
                token = obj.optInt("token", 0),
                udpPort = obj.optInt("udp_port", 0),
                width = obj.optInt("width", 0),
                height = obj.optInt("height", 0),
                fps = obj.optInt("fps", 60),
                kbps = obj.optInt("kbps", 0),
                hevc = obj.optBoolean("hevc", false),
                chroma444 = obj.optBoolean("chroma_444", false),
                audio = obj.optBoolean("audio", false),
                clipboard = obj.optBoolean("clipboard", false),
                fileClip = obj.optBoolean("file_clip", false),
                fileClipBidir = obj.optBoolean("file_clip_bidir", false),
                fileBrowse = obj.optBoolean("file_browse", false),
                cursorInVideo = obj.optBoolean("cursor_in_video", false),
                telemetry = obj.optBoolean("telemetry", false),
                displayId = obj.optInt("display_id", 0),
                displays = DisplayInfo.listFromJson(obj.optJSONArray("displays")),
                hostName = obj.optString("host_name", ""),
                hostOs = obj.optInt("host_os", 0),
                peerIp = obj.optString("peer_ip", ""),
                caps = obj.optLong("caps", 0L).toInt(),
            )
        }
    }
}

data class RemoteCombo(
    val index: Int,
    val label: String,
    val keys: String,
    val scancodes: List<Int>,
) {
    companion object {
        fun listFromJson(raw: String): List<RemoteCombo> {
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val codesArr = obj.optJSONArray("scancodes")
                    val codes = buildList {
                        if (codesArr != null) {
                            for (j in 0 until codesArr.length()) {
                                add(codesArr.optInt(j))
                            }
                        }
                    }
                    add(
                        RemoteCombo(
                            index = obj.optInt("index", i),
                            label = obj.optString("label"),
                            keys = obj.optString("keys"),
                            scancodes = codes,
                        ),
                    )
                }
            }
        }

        /** Fallback combos matching UI_SPEC.md & crates/core/src/session_ui.rs. */
        fun fallbackForHostOs(hostOs: Int): List<RemoteCombo> = if (hostOs == 1) {
            listOf(
                RemoteCombo(0, L10n.tr("开始菜单", "Start Menu"), "Win", listOf(0xE05B)),
                RemoteCombo(1, L10n.tr("切换窗口", "Switch Window"), "Alt+Tab", listOf(0x38, 0x0F)),
                RemoteCombo(2, L10n.tr("任务视图", "Task View"), "Win+Tab", listOf(0xE05B, 0x0F)),
                RemoteCombo(3, L10n.tr("显示桌面", "Show Desktop"), "Win+D", listOf(0xE05B, 0x20)),
                RemoteCombo(4, L10n.tr("任务管理器", "Task Manager"), "Ctrl+Shift+Esc", listOf(0x1D, 0x2A, 0x01)),
                RemoteCombo(5, L10n.tr("文件资源管理器", "File Explorer"), "Win+E", listOf(0xE05B, 0x12)),
                RemoteCombo(6, L10n.tr("运行", "Run"), "Win+R", listOf(0xE05B, 0x13)),
                RemoteCombo(7, L10n.tr("截图", "Screenshot"), "Win+Shift+S", listOf(0xE05B, 0x2A, 0x1F)),
                RemoteCombo(8, L10n.tr("关闭窗口", "Close Window"), "Alt+F4", listOf(0x38, 0x3E)),
                RemoteCombo(9, L10n.tr("切换输入法", "Switch Input"), "Win+Space", listOf(0xE05B, 0x39)),
            )
        } else {
            listOf(
                RemoteCombo(0, L10n.tr("强制退出应用", "Force Quit"), "⌘⌥Esc", listOf(0xE05B, 0x38, 0x01)),
                RemoteCombo(1, L10n.tr("Spotlight 搜索", "Spotlight"), "⌘Space", listOf(0xE05B, 0x39)),
                RemoteCombo(2, L10n.tr("切换应用", "Switch App"), "⌘Tab", listOf(0xE05B, 0x0F)),
                RemoteCombo(3, L10n.tr("调度中心", "Mission Control"), "⌃↑", listOf(0x1D, 0xE048)),
                RemoteCombo(4, L10n.tr("截屏 / 录屏", "Screenshot"), "⌘⇧5", listOf(0xE05B, 0x2A, 0x06)),
                RemoteCombo(5, L10n.tr("切换输入法", "Switch Input"), "⌃Space", listOf(0x1D, 0x39)),
                RemoteCombo(6, L10n.tr("关闭窗口", "Close Window"), "⌘W", listOf(0xE05B, 0x11)),
                RemoteCombo(7, L10n.tr("退出应用", "Quit App"), "⌘Q", listOf(0xE05B, 0x10)),
                RemoteCombo(8, L10n.tr("锁定屏幕", "Lock Screen"), "⌃⌘Q", listOf(0x1D, 0xE05B, 0x10)),
            )
        }
    }
}

data class RemoteFileEntry(
    val name: String,
    val path: String,
    val kind: String,
    val size: Long,
    val modifiedMs: Long,
) {
    val isNavigable: Boolean get() = kind == "folder" || kind == "drive" || kind == "place"
    val isDownloadable: Boolean get() = kind == "file" || kind == "folder"

    companion object {
        fun parseListing(raw: String): RemoteDirListing {
            val obj = runCatching { JSONObject(raw) }.getOrNull()
                ?: return RemoteDirListing(error = L10n.tr("解析目录响应失败", "Failed to parse directory response"))
            if (obj.has("error")) {
                return RemoteDirListing(error = obj.optString("error", L10n.tr("无法读取目录", "Unable to read directory")))
            }
            val arr = obj.optJSONArray("entries")
            val entries = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val e = arr.optJSONObject(i) ?: continue
                        add(
                            RemoteFileEntry(
                                name = e.optString("name"),
                                path = e.optString("path"),
                                kind = e.optString("kind"),
                                size = e.optLong("size", 0L),
                                modifiedMs = e.optLong("modified_ms", 0L),
                            ),
                        )
                    }
                }
            }
            val parent = if (obj.isNull("parent")) null else obj.optString("parent", "")
            return RemoteDirListing(
                dir = obj.optString("dir", ""),
                parent = parent,
                entries = entries,
            )
        }
    }
}

data class RemoteDirListing(
    val dir: String = "",
    val parent: String? = null,
    val entries: List<RemoteFileEntry> = emptyList(),
    val error: String? = null,
)

data class TransferItem(
    val dir: String,
    val title: String,
    val detail: String,
    val fraction: Float?,
    val cancelling: Boolean,
) {
    companion object {
        fun listFromJson(raw: String): List<TransferItem> {
            if (raw.isBlank()) return emptyList()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val fraction = if (obj.isNull("fraction")) null else obj.optDouble("fraction", 0.0).toFloat()
                    add(
                        TransferItem(
                            dir = obj.optString("dir"),
                            title = obj.optString("title"),
                            detail = obj.optString("detail"),
                            fraction = fraction,
                            cancelling = obj.optBoolean("cancelling", false),
                        ),
                    )
                }
            }
        }
    }
}

data class StatsSnapshot(
    val width: Int = 0,
    val height: Int = 0,
    val codecLabel: String = "",
    val fps: Int = 0,
    val rttMs: Int = 0,
    val mbps: Double = 0.0,
    val decodeMs: Double = 0.0,
) {
    fun formatLine(): String {
        val res = if (width > 0 && height > 0) "${width}×$height " else ""
        val codecPart = if (codecLabel.isNotEmpty()) "$codecLabel · " else ""
        return "${res}${codecPart}$fps fps · RTT $rttMs ms · ${String.format("%.1f", mbps)} Mbit/s"
    }
}

data class EndpointParseResult(
    val host: String,
    val port: Int,
)

object AddressParser {
    fun parseHostPort(input: String, defaultPort: Int = SavedHost.DEFAULT_PORT): EndpointParseResult? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        // Handle IPv6 [addr]:port
        if (trimmed.startsWith("[")) {
            val closeIdx = trimmed.indexOf(']')
            if (closeIdx <= 1) return null
            val addr = trimmed.substring(1, closeIdx).trim()
            val rest = trimmed.substring(closeIdx + 1)
            val port = if (rest.startsWith(":")) {
                rest.substring(1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            } else if (rest.isEmpty()) {
                defaultPort
            } else {
                return null
            }
            return EndpointParseResult(addr, port)
        }
        val colonCount = trimmed.count { it == ':' }
        return if (colonCount == 1) {
            val idx = trimmed.indexOf(':')
            val addr = trimmed.substring(0, idx).trim()
            val port = trimmed.substring(idx + 1).trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            if (addr.isEmpty()) null else EndpointParseResult(addr, port)
        } else if (colonCount == 0) {
            EndpointParseResult(trimmed, defaultPort)
        } else {
            // Bare IPv6
            EndpointParseResult(trimmed, defaultPort)
        }
    }
}
