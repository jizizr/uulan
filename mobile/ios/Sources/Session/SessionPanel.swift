import PhotosUI
import SwiftUI
import UulanAppleCore

// MARK: - 操作 Panel

/// A page of the panel. Each opens over the one before, in the same place: the panel never grows
/// sideways over the picture.
enum PanelPage: Hashable {
    case display, superScreen, codec, resolution
    case security
    case input
    case more, files, network, toolbar

    var title: String {
        switch self {
        case .display: return UulanL10n.tr("显示", "Display")
        case .superScreen: return UulanL10n.tr("超级屏", "Super Screen")
        case .codec: return UulanL10n.tr("编码", "Codec")
        case .resolution: return UulanL10n.tr("传输分辨率上限", "Max resolution")
        case .security: return UulanL10n.tr("安全", "Security")
        case .input: return UulanL10n.tr("鼠标与键盘", "Mouse & Keyboard")
        case .more: return UulanL10n.tr("更多", "More")
        case .files: return UulanL10n.tr("文件传输", "File transfer")
        case .network: return UulanL10n.tr("网络状态", "Network")
        case .toolbar: return UulanL10n.tr("自动隐藏工具栏", "Auto-hide toolbar")
        }
    }
}

struct SessionPanel: View {
    @ObservedObject var viewModel: SessionViewModel

    @State private var path: [PanelPage] = []
    @State private var goingBack = false
    @State private var pickedPhoto: PhotosPickerItem?

    var body: some View {
        ZStack {
            page(path.last)
                .id(path.last)
                .transition(.asymmetric(
                    insertion: .move(edge: goingBack ? .leading : .trailing).combined(with: .opacity),
                    removal: .opacity
                ))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipped()
        .environment(\.colorScheme, .dark)
        .accessibilityAction(.escape) { back() }
    }

    private func go(_ next: PanelPage) {
        goingBack = false
        withAnimation(.easeOut(duration: 0.2)) { path.append(next) }
    }

    private func back() {
        guard !path.isEmpty else {
            viewModel.showControlPanel = false
            return
        }
        goingBack = true
        withAnimation(.easeOut(duration: 0.2)) { _ = path.removeLast() }
    }

    @ViewBuilder private func page(_ p: PanelPage?) -> some View {
        VStack(spacing: 0) {
            if let p { header(p.title) } else { statusLine }
            ScrollView(showsIndicators: false) {
                VStack(spacing: 10) {
                    switch p {
                    case nil: root
                    case .display: display
                    case .superScreen: superScreen
                    case .codec: codec
                    case .resolution: resolution
                    case .security: security
                    case .input: inputPage
                    case .more: more
                    case .files: files
                    case .network: network
                    case .toolbar: toolbar
                    }
                }
                .padding(.horizontal, 12)
                .padding(.bottom, 14)
            }
        }
    }

    private func header(_ title: String) -> some View {
        ZStack {
            Text(title)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(.white)
                .accessibilityAddTraits(.isHeader)
            HStack {
                Button(action: back) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(width: 48, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(UulanL10n.tr("返回", "Back"))
                Spacer()
            }
        }
        .frame(height: 44)
        .padding(.bottom, 4)
    }

    // MARK: Root

    /// Whether whoever is at the other computer can see what is done there, and the way to change it.
    private var statusLine: some View {
        let (symbol, text, tint): (String, String, Color) = {
            switch viewModel.privacyState {
            case P.privacyOn: return ("checkmark.shield.fill", UulanL10n.tr("隐私屏已开启，对方屏幕看不到操作", "Privacy Screen is on; remote screen is hidden"), Color.green)
            case P.privacyDisplaysOff: return ("checkmark.shield.fill", UulanL10n.tr("对方屏幕已熄灭", "Remote display is off"), Color.green)
            default: return ("exclamationmark.shield.fill", UulanL10n.tr("对方屏幕能看到你的操作", "Remote screen is visible"), Color.orange)
            }
        }()
        return Button { go(.security) } label: {
            HStack(spacing: 6) {
                Image(systemName: symbol).foregroundStyle(tint)
                Text(text).foregroundStyle(Color.white.opacity(0.85))
                Image(systemName: "chevron.right")
                    .font(.system(size: 9, weight: .semibold))
                    .foregroundStyle(Color.white.opacity(0.45))
                Spacer(minLength: 0)
            }
            .font(.system(size: 12))
            .lineLimit(1)
            .padding(.horizontal, 16)
            .frame(height: 38)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    @ViewBuilder private var root: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                PanelTile(symbol: "power", title: UulanL10n.tr("退出远控", "Disconnect"), tint: PanelStyle.danger) {
                    viewModel.showControlPanel = false
                    viewModel.disconnect()
                }
                if ScreenOrientation.canRotate {
                    PanelTile(symbol: "rectangle.landscape.rotate", title: UulanL10n.tr("旋转屏幕", "Rotate")) {
                        ScreenOrientation.rotate()
                    }
                }
                PanelTile(
                    symbol: viewModel.settings.audio ? "speaker.wave.2.fill" : "speaker.slash.fill",
                    title: UulanL10n.tr("声音", "Audio"),
                    active: viewModel.settings.audio,
                    enabled: !viewModel.isReconnecting
                ) { viewModel.toggleAudio() }
                PanelTile(symbol: "eye", title: UulanL10n.tr("仅观看", "View only"), active: viewModel.viewOnly) {
                    viewModel.toggleViewOnly()
                }
                fitTile
                PanelTile(symbol: "arrow.clockwise", title: UulanL10n.tr("刷新画面", "Refresh")) { viewModel.requestKeyframe() }
            }
            .padding(.horizontal, 12)
        }
        .padding(.horizontal, -12)

        PanelHeading(text: UulanL10n.tr("操作", "Controls"))
        PanelCard {
            PanelToggle(
                title: UulanL10n.tr("游戏模式", "Game Mode"),
                note: UulanL10n.tr("指针锁在对方画面里，适合转视角的游戏", "Locks pointer for camera-look games"),
                enabled: !viewModel.isReconnecting,
                isOn: viewModel.gameMode
            ) { viewModel.toggleGameMode() }
        }
        PanelCard {
            VStack(spacing: 8) {
                PanelSegments(
                    options: TouchInputMode.allCases.map { .init(value: $0, title: $0.label) },
                    selection: viewModel.inputMode
                ) { viewModel.inputMode = $0 }
                PanelNote(text: viewModel.inputMode.description)
                    .padding(.horizontal, 4)
            }
            .padding(10)
            if viewModel.inputMode == .trackpad {
                PanelToggle(title: UulanL10n.tr("显示鼠标按键", "Show mouse buttons"), isOn: viewModel.mobilePrefs.showMouseButtons) {
                    viewModel.mobilePrefs.showMouseButtons.toggle()
                }
            }
        }
        PanelCard {
            PanelRow(title: UulanL10n.tr("显示", "Display")) { go(.display) }
            PanelRow(title: UulanL10n.tr("安全", "Security")) { go(.security) }
            PanelRow(title: UulanL10n.tr("鼠标与键盘", "Mouse & Keyboard")) { go(.input) }
            PanelRow(title: UulanL10n.tr("更多", "More")) { go(.more) }
        }
    }

    private var fitTile: some View {
        PanelTile(
            symbol: viewModel.isZoomed ? "arrow.down.right.and.arrow.up.left" : "arrow.up.left.and.arrow.down.right",
            title: viewModel.isZoomed ? UulanL10n.tr("完整显示", "Fit") : UulanL10n.tr("铺满屏幕", "Fill")
        ) {
            if viewModel.isZoomed { viewModel.onShowWhole?() } else { viewModel.onFillScreen?() }
        }
    }

    // MARK: 显示

    private func change(_ edit: (inout UulanConnectionSettings) -> Void) {
        var s = viewModel.settings
        edit(&s)
        if s != viewModel.settings { viewModel.applySettings(s) }
    }

    /// For the picture as it is sent now: a phone's is far smaller than the host's screen.
    private func mbps(_ q: UulanQuality) -> Int {
        var s = viewModel.settings
        s.quality = q
        let size = (width: Int(viewModel.streamSize.width), height: Int(viewModel.streamSize.height))
        return Int((Double(s.bitrateKbps(size: size)) / 1000).rounded())
    }

    @ViewBuilder private var display: some View {
        let s = viewModel.settings
        let ready = !viewModel.isReconnecting
        let custom = s.quality == .custom

        PanelHeading(text: UulanL10n.tr("帧率与画质", "Frame rate & Quality"))
        PanelCard {
            VStack(spacing: 8) {
                PanelSegments(
                    options: UulanConnectionSettings.fpsChoices.map { .init(value: $0, title: UulanL10n.tr("\($0)帧", "\($0)")) },
                    selection: s.fps,
                    enabled: ready
                ) { f in change { $0.fps = f } }
                PanelSegments(
                    options: [.init(value: false, title: UulanL10n.tr("预设画质", "Preset")), .init(value: true, title: UulanL10n.tr("自定义码率", "Custom"))],
                    selection: custom,
                    enabled: ready
                ) { on in change { $0.quality = on ? .custom : .ultra } }
                if !custom {
                    PanelSegments(
                        options: UulanQuality.allCases.filter { $0 != .custom }.map {
                            .init(value: $0, title: $0.label, detail: "\(mbps($0))M")
                        },
                        selection: s.quality,
                        enabled: ready
                    ) { q in change { $0.quality = q } }
                }
            }
            .padding(10)
            if custom {
                PanelSlider(
                    title: UulanL10n.tr("码率上限", "Bitrate limit"),
                    value: Double(s.customMbps),
                    range: 2...400,
                    step: 2,
                    label: { "\(Int($0)) Mbit/s" }
                ) { v in change { $0.customMbps = Int(v) } }
                    .disabled(!ready)
            }
            let mbMin = Int((Double(mbps(s.quality)) * 60 / 8).rounded())
            PanelNote(text: UulanL10n.tr(
                "用流量时最多约 \(mbMin) MB/分钟，画面不动时少得多",
                "Up to ~\(mbMin) MB/min on continuous motion; much less when idle"
            ))
                .padding(.horizontal, 14)
                .padding(.bottom, 10)
        }

        if viewModel.info.displays.count > 0 {
            PanelHeading(text: UulanL10n.tr("多显示屏管理", "Displays"))
            PanelCard {
                ForEach(viewModel.info.displays) { d in
                    PanelChoice(
                        title: viewModel.displayLabel(d.id),
                        detail: "\(d.width)×\(d.height)\(d.main ? UulanL10n.tr(" · 主屏", " · Primary") : "")",
                        chosen: d.id == viewModel.info.displayId,
                        enabled: ready
                    ) { viewModel.switchDisplay(to: d.id) }
                }
                if viewModel.can(P.capSuperScreen), !superScreens.isEmpty {
                    PanelRow(title: UulanL10n.tr("超级屏", "Super Screen"), value: viewModel.superScreen >= 0 ? UulanL10n.tr("已开启", "On") : UulanL10n.tr("关闭", "Off")) { go(.superScreen) }
                }
            }
        }

        PanelHeading(text: UulanL10n.tr("画面", "Video"))
        PanelCard {
            PanelRow(title: UulanL10n.tr("传输分辨率上限", "Max resolution"), value: s.maxResolution.shortLabel) { go(.resolution) }
            PanelRow(title: UulanL10n.tr("编码", "Codec"), value: s.codec.label) { go(.codec) }
            PanelToggle(
                title: UulanL10n.tr("4:4:4 清晰文字", "4:4:4 Clear Text"),
                note: !hevc444Supported() ? UulanL10n.tr("这台设备不能硬件解码", "No HW decode on this device") : (s.codec == .h264 ? UulanL10n.tr("要用 HEVC 编码", "Requires HEVC") : UulanL10n.tr("小字和彩色文字更清楚，码率更高", "Sharper small & colored text; higher bitrate")),
                enabled: ready && hevc444Supported() && s.codec != .h264,
                isOn: s.chroma444
            ) { viewModel.toggleChroma444() }
            PanelToggle(
                title: UulanL10n.tr("光标画进视频", "Render cursor in video"),
                enabled: ready,
                isOn: s.cursorInVideo
            ) { viewModel.toggleCursorInVideo() }
        }
        PanelNote(text: UulanL10n.tr(
            "画面按手机屏幕的大小传，放大后自动换成更清楚的一档，不用手动调分辨率。",
            "Video scales to device size automatically and sharpens when zoomed in."
        ))
            .padding(.horizontal, 4)
    }

    private var superScreens: [(index: Int, label: String)] {
        MobileBridge.superScreens(hostOS: viewModel.info.hostOS)
    }

    @ViewBuilder private var superScreen: some View {
        PanelNote(text: UulanL10n.tr(
            "对方的窗口集中到一块选定大小的虚拟显示器上，实体显示器不出画面。再点一次恢复。",
            "Moves remote windows onto a virtual display and blanks physical screens. Tap again to restore."
        ))
            .padding(.horizontal, 4)
        PanelCard {
            ForEach(superScreens, id: \.index) { i, label in
                PanelChoice(title: label, chosen: viewModel.superScreen == i) {
                    viewModel.pickSuperScreen(i)
                }
            }
        }
    }

    @ViewBuilder private var codec: some View {
        PanelCard {
            ForEach(UulanCodecPref.allCases.filter { $0 != .hevc || hevcDecodeSupported() }) { c in
                PanelChoice(
                    title: c.label,
                    detail: c == .auto ? UulanL10n.tr("两边都支持时用 HEVC", "Uses HEVC when supported") : nil,
                    chosen: c == viewModel.settings.codec,
                    enabled: !viewModel.isReconnecting
                ) { change { $0.codec = c } }
            }
        }
    }

    @ViewBuilder private var resolution: some View {
        PanelCard {
            ForEach(UulanResolution.allCases) { r in
                PanelChoice(
                    title: r.label,
                    chosen: r == viewModel.settings.maxResolution,
                    enabled: !viewModel.isReconnecting
                ) { change { $0.maxResolution = r } }
            }
        }
        PanelNote(text: UulanL10n.tr(
            "一般不用限制。对方显卡编码太慢、帧率上不去时再选低一档。",
            "Usually no limit is needed. Lower only if the remote encoder struggles."
        ))
            .padding(.horizontal, 4)
    }

    // MARK: 安全

    @ViewBuilder private var security: some View {
        let cover = viewModel.can(P.capPrivacyCover)
        let dark = viewModel.can(P.capDisplaysOff)
        if cover || dark {
            PanelCard {
                if cover {
                    PanelToggle(
                        title: UulanL10n.tr("隐私屏", "Privacy Screen"),
                        note: UulanL10n.tr("对方屏幕盖黑，这边照常看到桌面", "Covers the remote screen while you keep viewing"),
                        enabled: viewModel.privacySupported,
                        isOn: viewModel.privacyState == P.privacyOn
                    ) { viewModel.togglePrivacy() }
                }
                if dark {
                    PanelToggle(
                        title: UulanL10n.tr("熄屏", "Display Off"),
                        note: UulanL10n.tr("对方的显示器不出画面，断开后自动恢复", "Turns off remote physical displays; restores on disconnect"),
                        enabled: viewModel.privacySupported,
                        isOn: viewModel.privacyState == P.privacyDisplaysOff
                    ) { viewModel.toggleDisplaysOff() }
                }
            }
        }
        if !viewModel.privacySupported || !(cover || dark) {
            PanelNote(text: UulanL10n.tr("对方系统不支持隐私屏", "Privacy Screen is not supported on remote OS"))
                .padding(.horizontal, 4)
        }
        if viewModel.can(P.capPrivacyImage) {
            PanelCard {
                PhotosPicker(selection: $pickedPhoto, matching: .images) {
                    HStack {
                        Text(UulanL10n.tr("隐私屏图片", "Privacy screen image")).foregroundStyle(.white)
                        Spacer()
                        Text(viewModel.hasPrivacyImage ? UulanL10n.tr("更换", "Change") : UulanL10n.tr("选择图片", "Choose")).foregroundStyle(PanelStyle.accentText)
                    }
                    .font(.system(size: 14))
                    .padding(.horizontal, 14)
                    .frame(minHeight: PanelStyle.rowHeight)
                    .contentShape(Rectangle())
                }
                .onChange(of: pickedPhoto) { item in
                    guard let item else { return }
                    pickedPhoto = nil
                    Task {
                        if let data = try? await item.loadTransferable(type: Data.self) {
                            await MainActor.run { viewModel.setPrivacyImage(data) }
                        }
                    }
                }
                if viewModel.hasPrivacyImage {
                    PanelRow(title: UulanL10n.tr("恢复黑屏", "Reset to black"), goesOn: false, tint: .orange) { viewModel.setPrivacyImage(nil) }
                }
            }
        }
    }

    // MARK: 鼠标与键盘

    @ViewBuilder private var inputPage: some View {
        PanelHeading(text: UulanL10n.tr("鼠标", "Mouse"))
        PanelCard {
            PanelSlider(
                title: UulanL10n.tr("指针速度", "Pointer speed"),
                value: viewModel.mobilePrefs.pointerSensitivity,
                range: 0.25...2.5,
                step: 0.05,
                label: { String(format: "%.2f×", $0) }
            ) { viewModel.mobilePrefs.pointerSensitivity = $0 }
            PanelToggle(
                title: UulanL10n.tr("自然滚动", "Natural scrolling"),
                note: UulanL10n.tr("双指滑动时，画面跟着手指走", "Content follows fingers when scrolling"),
                isOn: viewModel.mobilePrefs.naturalScroll
            ) { viewModel.mobilePrefs.naturalScroll.toggle() }
            PanelToggle(title: UulanL10n.tr("震动反馈", "Haptics"), isOn: viewModel.mobilePrefs.hapticFeedback) {
                viewModel.mobilePrefs.hapticFeedback.toggle()
            }
        }
        PanelHeading(text: UulanL10n.tr("键盘", "Keyboard"))
        PanelCard {
            if viewModel.info.hostOS == P.osWindows {
                PanelToggle(title: UulanL10n.tr("⌘ 与 Control 互换", "Swap ⌘ and Control"), isOn: viewModel.settings.swapCtrlCmd) {
                    viewModel.toggleSwapCmdCtrl()
                }
            }
            PanelRow(title: UulanL10n.tr("释放所有按键", "Release all keys"), goesOn: false) { viewModel.releaseAllInput() }
        }
    }

    // MARK: 更多

    @ViewBuilder private var more: some View {
        PanelCard {
            PanelRow(title: UulanL10n.tr("文件传输", "File transfer")) { go(.files) }
            PanelRow(title: UulanL10n.tr("网络状态", "Network"), value: "\(viewModel.statsSnapshot.rttMs) ms") { go(.network) }
            PanelRow(title: UulanL10n.tr("自动隐藏工具栏", "Auto-hide toolbar"), value: viewModel.mobilePrefs.toolbarHiding.label) { go(.toolbar) }
        }
        PanelCard {
            PanelToggle(
                title: UulanL10n.tr("剪贴板同步", "Clipboard sync"),
                enabled: !viewModel.isReconnecting,
                isOn: viewModel.settings.clipboard
            ) { viewModel.toggleClipboard() }
            PanelRow(title: UulanL10n.tr("发送剪贴板文字", "Send clipboard text"), goesOn: false) { viewModel.sendClipboardNow() }
        }
        PanelCard {
            PanelToggle(title: UulanL10n.tr("保持屏幕常亮", "Keep screen awake"), isOn: viewModel.mobilePrefs.keepScreenAwake) {
                viewModel.mobilePrefs.keepScreenAwake.toggle()
            }
        }
    }

    @ViewBuilder private var files: some View {
        PanelCard {
            PanelRow(title: UulanL10n.tr("发送文件…", "Send files…"), goesOn: false) {
                viewModel.showControlPanel = false
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) { viewModel.showDocumentPicker = true }
            }
            PanelRow(title: UulanL10n.tr("从对方下载…", "Download from remote…"), goesOn: false) { viewModel.openRemoteFilesBrowser() }
            if viewModel.can(P.capFilePull) {
                PanelRow(title: UulanL10n.tr("接收对方复制的文件", "Receive copied files"), goesOn: false) { viewModel.pullRemoteCopiedFiles() }
            }
        }
        if !viewModel.transferRows.isEmpty {
            PanelCard {
                PanelRow(title: UulanL10n.tr("取消所有传输", "Cancel all transfers"), goesOn: false, tint: PanelStyle.danger) { viewModel.cancelAllTransfers() }
            }
        }
    }

    @ViewBuilder private var network: some View {
        let s = viewModel.statsSnapshot
        PanelCard {
            fact(UulanL10n.tr("往返延迟", "RTT"), "\(s.rttMs) ms")
            fact(UulanL10n.tr("画面", "Video"), "\(s.width)×\(s.height)")
            fact(UulanL10n.tr("帧率", "FPS"), UulanL10n.tr("\(s.fps) 帧", "\(s.fps) fps"))
            fact(UulanL10n.tr("码率", "Bitrate"), String(format: "%.1f Mbit/s", s.mbps))
            fact(UulanL10n.tr("编码", "Codec"), s.codecLabel)
            fact(UulanL10n.tr("对方", "Host"), viewModel.info.hostName.isEmpty ? viewModel.info.peerIP : viewModel.info.hostName)
            fact(UulanL10n.tr("已连接", "Duration"), viewModel.formatElapsedDuration())
        }
        PanelCard {
            PanelToggle(title: UulanL10n.tr("在画面旁显示统计", "Show stats beside video"), isOn: viewModel.showStats) { viewModel.showStats.toggle() }
        }
    }

    private func fact(_ name: String, _ value: String) -> some View {
        HStack {
            Text(name).foregroundStyle(.white)
            Spacer()
            Text(value).foregroundStyle(PanelStyle.secondary).monospacedDigit().lineLimit(1)
        }
        .font(.system(size: 13.5))
        .padding(.horizontal, 14)
        .frame(minHeight: 38)
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var toolbar: some View {
        PanelCard {
            ForEach(ToolbarHiding.allCases) { h in
                PanelChoice(title: h.label, chosen: h == viewModel.mobilePrefs.toolbarHiding) {
                    viewModel.mobilePrefs.toolbarHiding = h
                }
            }
        }
        PanelNote(text: UulanL10n.tr(
            "收起后屏幕边上留一个小标签，点它工具栏就回来，几秒不用再自己收起。",
            "Leaves a small edge tab when hidden; tap it to show the toolbar briefly."
        ))
            .padding(.horizontal, 4)
    }
}
