import SwiftUI
import UulanAppleCore

struct AboutView: View {
    @ObservedObject var updates: UpdateChecker
    @Environment(\.openURL) private var openURL

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 6) {
                    Text(UulanL10n.tr("uulan 移动端控制端", "uulan Mobile Viewer"))
                        .font(.title3.weight(.semibold))
                    Text(UulanL10n.tr(
                        "极低延迟局域网直连远程桌面，使用 VideoToolbox 硬件解码与 AVSampleBufferDisplayLayer 直出显示，无服务器中转。",
                        "Low-latency direct LAN remote desktop using VideoToolbox hardware decoding and AVSampleBufferDisplayLayer with no relay server."
                    ))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 4)

                LabeledContent(UulanL10n.tr("版本", "Version"), value: AppVersion.display)
                LabeledContent(UulanL10n.tr("协议版本", "Protocol"), value: "v\(P.version)")
                LabeledContent(UulanL10n.tr("文件保存位置", "Downloads folder"), value: UulanL10n.tr("「文件」App › 我的设备 › uulan › Downloads", "Files › On My Device › uulan › Downloads"))
            }

            Section {
                Button {
                    updates.check(force: true)
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(updates.checking ? UulanL10n.tr("正在检查更新…", "Checking for updates…") : UulanL10n.tr("检查更新", "Check for updates"))
                                .foregroundStyle(.primary)
                            Text(updateStatus)
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        if updates.checking {
                            ProgressView()
                        }
                    }
                }
                .disabled(updates.checking)

                if let found = updates.found, let url = URL(string: found.url) {
                    Button {
                        openURL(url)
                    } label: {
                        VStack(alignment: .leading, spacing: 3) {
                            Label(UulanL10n.tr("前往下载 \(found.label)", "Download \(found.label)"), systemImage: "arrow.down.circle")
                            Text((found.notes.map { "· \($0)" } + [UpdateText.howTo(found)]).joined(separator: "\n"))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
            } header: {
                Text(UulanL10n.tr("更新", "Updates"))
            } footer: {
                Text(UulanL10n.tr(
                    "打开 app 时在后台查一次 GitHub 上的发布（最多 12 小时一次），只读版本号，不发送本机的任何信息。",
                    "Checks GitHub Releases in the background on launch (at most every 12 hours). Only reads the version number; no device data is sent."
                ))
            }

            Section(UulanL10n.tr("网络端口说明", "Network & Ports")) {
                LabeledContent("TCP 47800", value: UulanL10n.tr("控制信令、键鼠按键、剪贴板与文件互传", "Control, input, clipboard & file transfer"))
                LabeledContent("UDP 47801", value: UulanL10n.tr("低延迟音视频流、鼠标移动与 NACK 重传", "Video, audio, cursor & NACK"))
                LabeledContent("UDP 47802", value: UulanL10n.tr("局域网广播自动发现", "LAN broadcast discovery"))
            }

            Section(UulanL10n.tr("本机硬件解码能力", "Hardware Decoding")) {
                LabeledContent(UulanL10n.tr("H.264 硬件解码", "H.264 HW decode"), value: UulanL10n.tr("支持", "Supported"))
                LabeledContent(UulanL10n.tr("HEVC (H.265) 硬件解码", "HEVC (H.265) HW decode"), value: hevcDecodeSupported() ? UulanL10n.tr("支持", "Supported") : UulanL10n.tr("不支持", "Unsupported"))
                LabeledContent(UulanL10n.tr("HEVC 4:4:4 硬件解码", "HEVC 4:4:4 HW decode"), value: hevc444Supported() ? UulanL10n.tr("支持", "Supported") : UulanL10n.tr("不支持", "Unsupported"))
            }

            Section(UulanL10n.tr("触控与外接键鼠手势", "Touch & Peripheral Gestures")) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(UulanL10n.tr("触控板模式（默认）", "Trackpad Mode (Default)"))
                        .font(.subheadline.weight(.medium))
                    Text(UulanL10n.tr(
                        "• 单指拖动：移动远程鼠标指针\n• 单指轻点：左键点击\n• 长按半秒后拖动（或双击并按住拖动）：左键按住拖拽\n• 双指轻点：右键点击\n• 双指滑动：滚轮（放大时平移画面）\n• 三指轻点：中键点击\n• 双指捏合：1x–4x 缩放画面",
                        "• One-finger drag: move remote cursor\n• One-finger tap: left click\n• Long-press & drag (or double-tap & hold): left drag\n• Two-finger tap: right click\n• Two-finger drag: scroll (or pan when zoomed)\n• Three-finger tap: middle click\n• Pinch: zoom 1x–4x"
                    ))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 2)

                VStack(alignment: .leading, spacing: 6) {
                    Text(UulanL10n.tr("直触模式与虚拟鼠标", "Direct Touch & Virtual Mouse"))
                        .font(.subheadline.weight(.medium))
                    Text(UulanL10n.tr(
                        "• 单指轻点：直接点击目标位置；单指拖动：拖拽\n• 长按：右键点击（放大时单指平移，长按后拖动左键）\n• 可在控制面板开启「虚拟鼠标浮窗」辅助精准点击与滚轮",
                        "• One-finger tap: click where tapped; drag: drag\n• Long-press: right click (when zoomed: drag to pan, long-press drag to left-drag)\n• Enable floating mouse buttons in Controls for precise clicks and scrolling"
                    ))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 2)

                VStack(alignment: .leading, spacing: 6) {
                    Text(UulanL10n.tr("iPad 妙控键盘与蓝牙鼠标", "iPad Keyboard & Bluetooth Mouse"))
                        .font(.subheadline.weight(.medium))
                    Text(UulanL10n.tr(
                        "• 支持硬件鼠标悬停、左右键点击拖拽与滚轮\n• 自动隐藏系统圆点光标，零延迟绘制远端真实光标\n• 完整 USB HID 键码映射，支持控制 Windows 时 ⌘ ↔ Ctrl 互换",
                        "• Supports mouse hover, buttons, drag, and scroll wheel\n• Hides system pointer and draws remote cursor directly\n• Full USB HID key mapping with ⌘ ↔ Ctrl swap for Windows"
                    ))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 2)
            }
        }
        .navigationTitle(UulanL10n.tr("关于", "About"))
    }

    private var updateStatus: String {
        if updates.checking { return UulanL10n.tr("正在连接 GitHub…", "Connecting to GitHub…") }
        if let found = updates.found {
            var s = UulanL10n.tr("有新版本 \(found.label)", "Update available: \(found.label)")
            if !found.date.isEmpty { s += UulanL10n.tr("（\(found.date) 发布）", " (released \(found.date))") }
            if found.version == updates.skipped { s += UulanL10n.tr("，已跳过", " (skipped)") }
            return s
        }
        if let error = updates.error { return UulanL10n.tr("检查失败：\(error)", "Check failed: \(error)") }
        if let at = updates.checkedAt {
            let formatted = at.formatted(.dateTime.month().day().hour().minute())
            return UulanL10n.tr("已是最新版本（\(formatted) 检查）", "Up to date (checked \(formatted))")
        }
        return UulanL10n.tr("还没检查过，轻触检查", "Not checked yet; tap to check")
    }
}

/// 更新提示里「怎么装」那句：IPA 没签名，要用装这一版时的工具重新签名安装。
enum UpdateText {
    static func howTo(_ u: AppUpdate) -> String {
        UulanL10n.tr(
            "到 GitHub 发布页下载 \(u.asset)，用装这一版时的工具（AltStore、SideStore、Sideloadly 或 TrollStore）安装，签名用同一个 Apple ID 就会直接覆盖升级，设置和连过的电脑都会保留。",
            "Download \(u.asset) from GitHub Releases and install with the same tool (AltStore, SideStore, Sideloadly, or TrollStore) and Apple ID. Settings and saved hosts are kept."
        )
    }
}
