import PhotosUI
import SwiftUI
import UulanAppleCore

struct SettingsView: View {
    @ObservedObject var appState: AppState
    @State private var pickedPrivacyPhoto: PhotosPickerItem?
    @State private var hasPrivacyImage = MobileBridge.hasPrivacyImage()
    @State private var privacyImageMessage: String?

    private var settingsBinding: Binding<UulanConnectionSettings> {
        Binding(
            get: { appState.connectionSettings },
            set: { appState.connectionSettings = $0 }
        )
    }

    var body: some View {
        Form {
            Section {
                Picker(UulanL10n.tr("默认帧率", "Default frame rate"), selection: settingsBinding.fps) {
                    ForEach(UulanConnectionSettings.fpsChoices, id: \.self) { f in
                        Text("\(f) fps").tag(f)
                    }
                }

                Picker(UulanL10n.tr("默认画质", "Default quality"), selection: settingsBinding.quality) {
                    ForEach(UulanQuality.allCases) { q in
                        Text(q == .custom ? UulanL10n.tr("自定义（\(appState.connectionSettings.customMbps) Mbit/s）", "Custom (\(appState.connectionSettings.customMbps) Mbit/s)") : q.label)
                            .tag(q)
                    }
                }

                if appState.connectionSettings.quality == .custom {
                    VStack(alignment: .leading) {
                        HStack {
                            Text(UulanL10n.tr("自定义码率", "Custom bitrate"))
                            Spacer()
                            Text("\(appState.connectionSettings.customMbps) Mbit/s")
                                .foregroundStyle(.secondary)
                                .monospacedDigit()
                        }
                        Slider(
                            value: Binding(
                                get: { Double(appState.connectionSettings.customMbps) },
                                set: {
                                    var s = appState.connectionSettings
                                    s.customMbps = Int($0.rounded())
                                    appState.connectionSettings = s
                                }
                            ),
                            in: 2...400,
                            step: 2
                        )
                    }
                }

                let hevcAvail = hevcDecodeSupported()
                let codecChoices = UulanCodecPref.allCases.filter { hevcAvail || $0 != .hevc }
                Picker(UulanL10n.tr("编码偏好", "Codec"), selection: settingsBinding.codec) {
                    ForEach(codecChoices) { c in
                        Text(c.label).tag(c)
                    }
                }
                if !hevcAvail {
                    HStack {
                        Text("HEVC (H.265)")
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text(UulanL10n.tr("本机不支持硬解", "No HW decode"))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                let allow444 = hevc444Supported() && appState.connectionSettings.codec != .h264
                if allow444 {
                    Toggle(UulanL10n.tr("4:4:4 清晰文字（办公/代码）", "4:4:4 Clear Text (Office/Code)"), isOn: settingsBinding.chroma444)
                } else {
                    HStack {
                        Text(UulanL10n.tr("4:4:4 清晰文字（办公/代码）", "4:4:4 Clear Text (Office/Code)"))
                            .foregroundStyle(.secondary)
                        Spacer()
                        Text(appState.connectionSettings.codec == .h264 ? UulanL10n.tr("仅 H.265 支持", "Requires HEVC") : UulanL10n.tr("本机不支持", "Unsupported"))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }

                Picker(UulanL10n.tr("传输分辨率上限", "Max stream resolution"), selection: settingsBinding.maxResolution) {
                    ForEach(UulanResolution.allCases) { r in
                        Text(r.label).tag(r)
                    }
                }
            } header: {
                Text(UulanL10n.tr("画面与编码", "Video & Codec"))
            } footer: {
                Text(UulanL10n.tr(
                    "画质只影响压缩程度（码率），不改变画面大小。传输分辨率默认按手机屏幕的大小，放大时自动更清楚；对方显卡编码太慢、帧率上不去时可以限制。自动编码会在 4K 及以上或启用 4:4:4 时优先使用 HEVC，其余低延迟场景使用 H.264。",
                    "Quality changes compression (bitrate) only, not resolution. Stream size defaults to device size and sharpens when zoomed; lower only if the host struggles. Auto prefers HEVC at 4K+ or with 4:4:4 enabled."
                ))
            }

            Section(UulanL10n.tr("功能与会话", "Features & Session")) {
                Toggle(UulanL10n.tr("传输系统声音", "Audio"), isOn: settingsBinding.audio)
                Toggle(UulanL10n.tr("剪贴板同步（文本与文件通知）", "Clipboard sync"), isOn: settingsBinding.clipboard)
                Toggle(UulanL10n.tr("光标画进视频", "Render cursor in video"), isOn: settingsBinding.cursorInVideo)
                Toggle(UulanL10n.tr("控制 Windows 时 ⌘ 与 Control 互换", "Swap ⌘ and Control on Windows"), isOn: settingsBinding.swapCtrlCmd)
                Toggle(UulanL10n.tr("默认显示性能统计", "Show stats by default"), isOn: Binding(
                    get: { appState.showStats },
                    set: { appState.showStats = $0 }
                ))

                PhotosPicker(selection: $pickedPrivacyPhoto, matching: .images) {
                    HStack {
                        Text(UulanL10n.tr("隐私屏图片", "Privacy screen image"))
                            .foregroundStyle(.primary)
                        Spacer()
                        Text(hasPrivacyImage ? UulanL10n.tr("已设置（更换）", "Set (Change)") : UulanL10n.tr("默认黑屏（选图）", "Black (Choose)"))
                            .foregroundStyle(.secondary)
                    }
                }
                .onChange(of: pickedPrivacyPhoto) { item in
                    guard let item else { return }
                    pickedPrivacyPhoto = nil
                    Task {
                        guard let raw = try? await item.loadTransferable(type: Data.self),
                              let jpeg = SessionViewModel.encodePrivacyJPEG(raw)
                        else {
                            await MainActor.run { privacyImageMessage = UulanL10n.tr("读取图片失败，请选择其他图片", "Failed to read image; choose another file") }
                            return
                        }
                        let err = MobileBridge.setPrivacyImage(jpeg)
                        await MainActor.run {
                            if let err {
                                privacyImageMessage = err
                            } else {
                                hasPrivacyImage = true
                                privacyImageMessage = nil
                            }
                        }
                    }
                }

                if hasPrivacyImage {
                    Button(UulanL10n.tr("恢复隐私屏黑屏", "Reset privacy screen to black"), role: .destructive) {
                        if let err = MobileBridge.setPrivacyImage(nil) {
                            privacyImageMessage = err
                        } else {
                            hasPrivacyImage = false
                            privacyImageMessage = nil
                        }
                    }
                }

                if let msg = privacyImageMessage {
                    Text(msg)
                        .font(.caption)
                        .foregroundStyle(.red)
                }
            }
            .onAppear {
                hasPrivacyImage = MobileBridge.hasPrivacyImage()
            }

            Section {
                Picker(UulanL10n.tr("默认操控模式", "Default touch mode"), selection: $appState.mobilePrefs.defaultInputMode) {
                    ForEach(TouchInputMode.allCases) { mode in
                        Text(mode.label).tag(mode)
                    }
                }
                Text(appState.mobilePrefs.defaultInputMode.description)
                    .font(.caption)
                    .foregroundStyle(.secondary)

                VStack(alignment: .leading) {
                    HStack {
                        Text(UulanL10n.tr("指针速度", "Pointer speed"))
                        Spacer()
                        Text(String(format: "%.2fx", appState.mobilePrefs.pointerSensitivity))
                            .foregroundStyle(.secondary)
                            .monospacedDigit()
                    }
                    Slider(value: $appState.mobilePrefs.pointerSensitivity, in: 0.25...2.5, step: 0.05)
                }

                Toggle(UulanL10n.tr("显示鼠标按键", "Show mouse buttons"), isOn: $appState.mobilePrefs.showMouseButtons)

                Toggle(UulanL10n.tr("自然滚动方向", "Natural scrolling"), isOn: $appState.mobilePrefs.naturalScroll)
                Toggle(UulanL10n.tr("显示本地虚拟光标", "Show local virtual cursor"), isOn: $appState.mobilePrefs.showTouchCursor)
                Toggle(UulanL10n.tr("点击触觉反馈", "Haptics"), isOn: $appState.mobilePrefs.hapticFeedback)
                Toggle(UulanL10n.tr("会话期间保持屏幕常亮", "Keep screen awake"), isOn: $appState.mobilePrefs.keepScreenAwake)
                Picker(UulanL10n.tr("自动隐藏工具栏", "Auto-hide toolbar"), selection: $appState.mobilePrefs.toolbarHiding) {
                    ForEach(ToolbarHiding.allCases) { h in
                        Text(h.label).tag(h)
                    }
                }
            } header: {
                Text(UulanL10n.tr("移动端操控", "Controls"))
            }

            Section(UulanL10n.tr("外观", "Appearance")) {
                Picker(UulanL10n.tr("主题外观", "Theme"), selection: Binding(
                    get: { appState.appearance },
                    set: { appState.appearance = $0 }
                )) {
                    ForEach(AppAppearance.allCases) { a in
                        Text(a.label).tag(a)
                    }
                }

                Picker(UulanL10n.tr("语言 / Language", "Language"), selection: Binding(
                    get: { appState.language },
                    set: { appState.language = $0 }
                )) {
                    ForEach(AppLanguage.allCases) { l in
                        Text(l.label).tag(l)
                    }
                }
            }
        }
        .navigationTitle(UulanL10n.tr("设置", "Settings"))
    }
}
