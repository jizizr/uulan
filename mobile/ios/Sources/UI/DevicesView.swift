import SwiftUI
import UulanAppleCore

private struct ConnectTarget: Identifiable {
    let id = UUID()
    let title: String
    let address: String
    let port: UInt16
    let os: UInt8?
    let displays: [DiscoveredDisplay]
    let initialDisplayId: UInt32
    let savedPassword: String
    /// Why it can't take a second screen now, or nil.
    var noSecondScreen: String?
}

struct DevicesView: View {
    @ObservedObject var appState: AppState

    @State private var manualAddress = ""
    @State private var manualPassword = ""
    @State private var rememberManualPassword = true
    @State private var showManualPassword = false
    @State private var selectedTarget: ConnectTarget?

    private var labels: SecondScreenLabels { MobileBridge.secondScreenLabels }

    private var currentPreset: ConnectionPreset? {
        let s = appState.connectionSettings
        if s.fps == 60 && s.quality == .smooth && s.codec == .auto && !s.chroma444 {
            return .officeSmooth
        }
        if s.fps == 120 && s.quality == .ultra && s.codec == .auto && !s.chroma444 {
            return .balanced120
        }
        if s.fps == 144 && s.quality == .original && s.codec == .auto && !s.chroma444 {
            return .gaming144
        }
        if s.fps == 90 && s.quality == .original && s.codec == .auto && s.chroma444 == hevc444Supported() {
            return .crispText444
        }
        return nil
    }

    var body: some View {
        List {
            UpdateBannerSection(updates: appState.updates)
            manualConnectSection
            presetsSection
            discoveredSection
            if !appState.config.hosts.isEmpty {
                recentHostsSection
            }
        }
        .navigationTitle(UulanL10n.tr("设备", "Devices"))
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    appState.refreshDiscovery()
                } label: {
                    if appState.isDiscovering {
                        ProgressView()
                    } else {
                        Image(systemName: "arrow.clockwise")
                    }
                }
                .disabled(appState.isDiscovering)
            }
        }
        .refreshable {
            appState.refreshDiscovery()
        }
        .onAppear {
            if appState.discoveredHosts.isEmpty {
                appState.refreshDiscovery()
            }
            if manualAddress.isEmpty, let first = appState.config.hosts.first {
                manualAddress = first.port == 47800 ? first.addr : "\(first.addr):\(first.port)"
                if !first.password.isEmpty {
                    manualPassword = first.password
                }
            }
        }
        .sheet(item: $selectedTarget) { target in
            ConnectSheet(appState: appState, target: target)
        }
    }

    private var manualConnectSection: some View {
        Section {
            HStack {
                Image(systemName: "network")
                    .foregroundStyle(.secondary)
                    .frame(width: 22)
                TextField(UulanL10n.tr("IP 地址或 IP:端口（默认 47800）", "IP address or IP:port (default 47800)"), text: $manualAddress)
                    .keyboardType(.URL)
                    .autocorrectionDisabled()
                    .textInputAutocapitalization(.never)
                    .onChange(of: manualAddress) { newValue in
                        if let parsed = AppState.parseAddress(newValue),
                           let saved = appState.savedHost(addr: parsed.host, port: parsed.port),
                           !saved.password.isEmpty {
                            manualPassword = saved.password
                        }
                    }
            }

            HStack {
                Image(systemName: "key")
                    .foregroundStyle(.secondary)
                    .frame(width: 22)
                Group {
                    if showManualPassword {
                        TextField(UulanL10n.tr("连接密码", "Password"), text: $manualPassword)
                    } else {
                        SecureField(UulanL10n.tr("连接密码", "Password"), text: $manualPassword)
                    }
                }
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)

                Button {
                    showManualPassword.toggle()
                } label: {
                    Image(systemName: showManualPassword ? "eye.slash" : "eye")
                        .foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
            }

            Toggle(UulanL10n.tr("记住密码", "Remember password"), isOn: $rememberManualPassword)

            HStack(spacing: 10) {
                Button {
                    connectManually(secondScreen: nil)
                } label: {
                    useLabel(labels.control, icon: "hand.tap")
                }
                .buttonStyle(.borderedProminent)
                Button {
                    connectManually(secondScreen: appState.usualSecondScreen)
                } label: {
                    useLabel(labels.screen, icon: "rectangle.split.2x1")
                }
                .buttonStyle(.bordered)
            }
            .disabled(
                manualAddress.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    || manualPassword.isEmpty
                    || appState.isConnecting
            )
        } header: {
            Text(UulanL10n.tr("手动直连", "Direct Connect"))
        } footer: {
            Text(UulanL10n.tr("仅限可信局域网直连，不经过中转服务器。", "Direct connection on a trusted LAN with no relay server."))
        }
    }

    /// Not a Label: a list tints its icon, which can't be seen on the filled button.
    private func useLabel(_ text: String, icon: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
            Text(text)
        }
        .frame(maxWidth: .infinity)
    }

    private func connectManually(secondScreen: SecondScreenUse?) {
        appState.connect(
            rawAddress: manualAddress,
            password: manualPassword,
            rememberPassword: rememberManualPassword,
            secondScreen: secondScreen
        )
    }

    private var presetsSection: some View {
        Section(UulanL10n.tr("连接预设", "Connection Presets")) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(ConnectionPreset.allCases) { preset in
                        let selected = currentPreset == preset
                        Button {
                            var next = appState.connectionSettings
                            preset.apply(to: &next)
                            appState.connectionSettings = next
                        } label: {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(preset.title)
                                    .font(.subheadline.weight(.semibold))
                                Text(preset.subtitle)
                                    .font(.caption2)
                                    .foregroundStyle(selected ? .white.opacity(0.85) : .secondary)
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(
                                selected ? Color.accentColor : Color(.secondarySystemGroupedBackground),
                                in: RoundedRectangle(cornerRadius: 10)
                            )
                            .foregroundStyle(selected ? .white : .primary)
                            .overlay(
                                RoundedRectangle(cornerRadius: 10)
                                    .stroke(selected ? Color.clear : Color.secondary.opacity(0.2), lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.vertical, 4)
            }
            .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
        }
    }

    private var discoveredSection: some View {
        Section {
            if appState.discoveredHosts.isEmpty {
                HStack(spacing: 10) {
                    if appState.isDiscovering {
                        ProgressView()
                        Text(UulanL10n.tr("正在搜索局域网设备…", "Searching for LAN devices…"))
                            .foregroundStyle(.secondary)
                    } else {
                        Image(systemName: "wifi")
                            .foregroundStyle(.secondary)
                        Text(UulanL10n.tr("未发现局域网设备，请确认被控端已打开「允许被控」", "No LAN devices found. Ensure \"Allow remote control\" is enabled on the host."))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.vertical, 6)
            } else {
                ForEach(appState.discoveredHosts) { host in
                    let saved = appState.savedHost(addr: host.addr, port: host.port)
                    Button {
                        selectedTarget = ConnectTarget(
                            title: host.name.isEmpty ? host.addr : host.name,
                            address: host.addr,
                            port: host.port,
                            os: host.os,
                            displays: host.displays,
                            initialDisplayId: saved?.displayId ?? 0,
                            savedPassword: saved?.password ?? "",
                            noSecondScreen: host.noSecondScreen
                        )
                    } label: {
                        HStack(spacing: 12) {
                            Image(systemName: host.isWindows ? "pc" : "desktopcomputer")
                                .font(.title2)
                                .foregroundStyle(Color.accentColor)
                                .frame(width: 32)

                            VStack(alignment: .leading, spacing: 3) {
                                HStack(spacing: 6) {
                                    Text(host.name.isEmpty ? host.addr : host.name)
                                        .font(.headline)
                                        .foregroundStyle(.primary)
                                    if saved != nil && !(saved?.password.isEmpty ?? true) {
                                        Text(UulanL10n.tr("已记密码", "Saved"))
                                            .font(.caption2)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(Color.accentColor.opacity(0.14), in: Capsule())
                                            .foregroundStyle(Color.accentColor)
                                    }
                                }
                                Text("\(host.osLabel) · \(host.port == 47800 ? host.addr : "\(host.addr):\(host.port)")")
                                    .font(.caption.monospacedDigit())
                                    .foregroundStyle(.secondary)
                                if let mainDisp = host.displays.first(where: { $0.main }) ?? host.displays.first {
                                    Text("\(mainDisp.width)×\(mainDisp.height)\(host.displays.count > 1 ? UulanL10n.tr(" 等 \(host.displays.count) 块屏", " +\(host.displays.count - 1)") : "")")
                                        .font(.caption2)
                                        .foregroundStyle(.secondary)
                                }
                            }

                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.tertiary)
                        }
                    }
                }
            }
        } header: {
            Text(UulanL10n.tr("局域网发现（UDP 47802）", "LAN Discovery (UDP 47802)"))
        }
    }

    private var recentHostsSection: some View {
        Section(UulanL10n.tr("最近连接", "Recent")) {
            ForEach(appState.config.hosts) { item in
                let discMatch = appState.discoveredHosts.first { $0.addr == item.addr && $0.port == item.port }
                let native = discMatch?.displays.first(where: { $0.id == item.displayId })
                    ?? discMatch?.displays.first(where: { $0.main })
                    ?? discMatch?.displays.first
                let asScreen = appState.wasScreen(of: item.addr, port: item.port)
                HStack(spacing: 8) {
                    Button {
                        if !item.password.isEmpty {
                            appState.connect(
                                rawAddress: "\(item.addr):\(item.port)",
                                password: item.password,
                                displayId: item.displayId,
                                nativeSize: native.map { ($0.width, $0.height) },
                                rememberPassword: true,
                                secondScreen: asScreen ? appState.usualSecondScreen : nil
                            )
                        } else {
                            selectedTarget = ConnectTarget(
                                title: item.name.isEmpty ? item.addr : item.name,
                                address: item.addr,
                                port: item.port,
                                os: item.os,
                                displays: discMatch?.displays ?? [],
                                initialDisplayId: item.displayId,
                                savedPassword: "",
                                noSecondScreen: discMatch?.noSecondScreen
                            )
                        }
                    } label: {
                        HStack(spacing: 12) {
                            Image(systemName: item.isWindows ? "pc" : "desktopcomputer")
                                .foregroundStyle(.secondary)
                                .frame(width: 28)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.name.isEmpty ? item.addr : item.name)
                                    .foregroundStyle(.primary)
                                Text(item.port == 47800 ? item.addr : "\(item.addr):\(item.port)")
                                    .font(.caption.monospacedDigit())
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            if !item.password.isEmpty {
                                Text(asScreen ? UulanL10n.tr("一键当副屏", "Second Screen") : UulanL10n.tr("一键直连", "Connect"))
                                    .font(.caption)
                                    .foregroundStyle(Color.accentColor)
                            } else {
                                Text(UulanL10n.tr("需输密码", "Password"))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .buttonStyle(.plain)

                    Button {
                        selectedTarget = ConnectTarget(
                            title: item.name.isEmpty ? item.addr : item.name,
                            address: item.addr,
                            port: item.port,
                            os: item.os,
                            displays: discMatch?.displays ?? [],
                            initialDisplayId: item.displayId,
                            savedPassword: item.password,
                            noSecondScreen: discMatch?.noSecondScreen
                        )
                    } label: {
                        Image(systemName: "slider.horizontal.3")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .padding(6)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(UulanL10n.tr("选择怎么连接", "Choose how to connect"))
                }
                .swipeActions(edge: .trailing) {
                    Button(role: .destructive) {
                        appState.forgetHost(item)
                    } label: {
                        Label(UulanL10n.tr("删除", "Delete"), systemImage: "trash")
                    }
                }
            }
        }
    }
}

private struct ConnectSheet: View {
    @ObservedObject var appState: AppState
    let target: ConnectTarget
    @Environment(\.dismiss) private var dismiss

    @State private var password: String
    @State private var rememberPassword = true
    @State private var selectedDisplayId: UInt32
    @State private var settings: UulanConnectionSettings
    @State private var asScreen: Bool

    init(appState: AppState, target: ConnectTarget) {
        self.appState = appState
        self.target = target
        self._password = State(initialValue: target.savedPassword)
        let savedId = target.displays.first(where: { $0.id == target.initialDisplayId })?.id
        let mainId = savedId ?? target.displays.first(where: { $0.main })?.id ?? target.displays.first?.id ?? 0
        self._selectedDisplayId = State(initialValue: mainId)
        self._settings = State(initialValue: appState.connectionSettings)
        self._asScreen = State(initialValue: target.noSecondScreen == nil && appState.wasScreen(of: target.address, port: target.port))
    }

    /// The chosen display's size, if known.
    private var selectedNative: (width: Int, height: Int)? {
        target.displays.first(where: { $0.id == selectedDisplayId }).map { ($0.width, $0.height) }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    UseChoice(asScreen: $asScreen, unavailable: target.noSecondScreen)
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                }

                Section(UulanL10n.tr("目标设备", "Target Device")) {
                    LabeledContent(UulanL10n.tr("名称", "Name"), value: target.title)
                    LabeledContent(UulanL10n.tr("地址", "Address"), value: target.port == 47800 ? target.address : "\(target.address):\(target.port)")
                    if target.displays.count > 1 && !asScreen {
                        Picker(UulanL10n.tr("显示器", "Display"), selection: $selectedDisplayId) {
                            ForEach(target.displays) { d in
                                Text("\(d.name.isEmpty ? UulanL10n.tr("显示器 \(d.id)", "Display \(d.id)") : d.name) (\(d.width)×\(d.height))")
                                    .tag(d.id)
                            }
                        }
                    }
                }

                Section(UulanL10n.tr("认证", "Authentication")) {
                    SecureField(UulanL10n.tr("请输入被控端密码", "Enter host password"), text: $password)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                    Toggle(UulanL10n.tr("记住密码", "Remember password"), isOn: $rememberPassword)
                }

                Section(UulanL10n.tr("本次连接画质", "Session Quality")) {
                    Picker(UulanL10n.tr("帧率", "Frame rate"), selection: $settings.fps) {
                        ForEach(UulanConnectionSettings.fpsChoices, id: \.self) { f in
                            Text("\(f) fps").tag(f)
                        }
                    }
                    Picker(UulanL10n.tr("画质", "Quality"), selection: $settings.quality) {
                        ForEach(UulanQuality.allCases) { q in
                            Text(settings.qualityLabel(q, native: selectedNative)).tag(q)
                        }
                    }
                    if settings.quality == .custom {
                        VStack(alignment: .leading) {
                            HStack {
                                Text(UulanL10n.tr("自定义码率", "Custom bitrate"))
                                Spacer()
                                Text("\(settings.customMbps) Mbit/s")
                                    .foregroundStyle(.secondary)
                                    .monospacedDigit()
                            }
                            Slider(
                                value: Binding(
                                    get: { Double(settings.customMbps) },
                                    set: { settings.customMbps = Int($0.rounded()) }
                                ),
                                in: 2...400,
                                step: 2
                            )
                        }
                    }
                    let hevcAvail = hevcDecodeSupported()
                    let codecChoices = UulanCodecPref.allCases.filter { hevcAvail || $0 != .hevc }
                    Picker(UulanL10n.tr("编码", "Codec"), selection: $settings.codec) {
                        ForEach(codecChoices) { c in
                            Text(c.label).tag(c)
                        }
                    }
                    let allow444 = hevc444Supported() && settings.codec != .h264
                    if allow444 {
                        Toggle(UulanL10n.tr("4:4:4 清晰文字（办公/代码）", "4:4:4 Clear Text (Office/Code)"), isOn: $settings.chroma444)
                    } else {
                        HStack {
                            Text(UulanL10n.tr("4:4:4 清晰文字", "4:4:4 Clear Text"))
                                .foregroundStyle(.secondary)
                            Spacer()
                            Text(settings.codec == .h264 ? UulanL10n.tr("仅 H.265 支持", "Requires HEVC") : UulanL10n.tr("本机不支持", "Unsupported"))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                    if !asScreen {
                        Toggle(UulanL10n.tr("声音", "Audio"), isOn: $settings.audio)
                        Toggle(UulanL10n.tr("剪贴板同步", "Clipboard sync"), isOn: $settings.clipboard)
                        Toggle(UulanL10n.tr("光标画进视频", "Render cursor in video"), isOn: $settings.cursorInVideo)
                        Picker(UulanL10n.tr("传输分辨率上限", "Max stream resolution"), selection: $settings.maxResolution) {
                            ForEach(UulanResolution.allCases) { r in
                                Text(r.label).tag(r)
                            }
                        }
                    }
                }
            }
            .navigationTitle(UulanL10n.tr("连接到 \(target.title)", "Connect to \(target.title)"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(UulanL10n.tr("取消", "Cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(asScreen ? UulanL10n.tr("开始当副屏", "Start Second Screen") : UulanL10n.tr("连接", "Connect")) {
                        let native = selectedNative
                        dismiss()
                        appState.connect(
                            rawAddress: "\(target.address):\(target.port)",
                            password: password,
                            displayId: selectedDisplayId,
                            nativeSize: native,
                            rememberPassword: rememberPassword,
                            overrideSettings: settings,
                            secondScreen: asScreen ? appState.usualSecondScreen : nil
                        )
                    }
                    .disabled(password.isEmpty)
                }
            }
        }
    }
}

/// 有新版本时设备页顶上的提示。
private struct UpdateBannerSection: View {
    @ObservedObject var updates: UpdateChecker
    @Environment(\.openURL) private var openURL

    var body: some View {
        if let update = updates.banner {
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Label(
                        update.nightly ? UulanL10n.tr("有新的测试版（\(update.version)）", "New nightly build (\(update.version))") : UulanL10n.tr("uulan 有新版本 \(update.version)", "uulan \(update.version) is available"),
                        systemImage: "arrow.down.circle.fill"
                    )
                    .font(.headline)
                    .foregroundStyle(Color.accentColor)
                    Text(detail(update))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                    HStack(spacing: 10) {
                        Button(UulanL10n.tr("前往下载", "Download")) {
                            if let url = URL(string: update.url) { openURL(url) }
                        }
                        .buttonStyle(.borderedProminent)
                        Button(UulanL10n.tr("稍后", "Later")) { updates.dismiss() }
                            .buttonStyle(.bordered)
                        Spacer(minLength: 0)
                        Button(UulanL10n.tr("跳过这个版本", "Skip this version")) { updates.skip() }
                            .buttonStyle(.borderless)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.vertical, 4)
            }
        }
    }

    private func detail(_ u: AppUpdate) -> String {
        if UulanL10n.isEn {
            var s = "Current: \(AppVersion.forUpdateCheck)"
            if !u.date.isEmpty { s += " (released \(u.date))" }
            return s + ". " + UpdateText.howTo(u)
        }
        var s = "当前是 \(AppVersion.forUpdateCheck)"
        if !u.date.isEmpty { s += "，新版 \(u.date) 发布" }
        return s + "。" + UpdateText.howTo(u)
    }
}
