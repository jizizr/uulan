# uulan

English | [简体中文](README.md)

A local-network remote desktop for controlling Windows and macOS computers (with Android, iOS, and browser viewers). Direct LAN only with no relay server, built to keep latency low enough that coding, video, and gaming feel local.

## Highlights

- **Region updates: full 144 Hz dragging and scrolling at 4K.** Only changed areas of the screen are encoded; dragged windows and scrolled pages are sent as lightweight block-copy instructions. On a Mac mini M4 host at 4K, dragging and scrolling jump from the ~100 fps full-frame hardware limit to 139–143 fps, cutting capture-to-display latency from 15.5 ms to 6.5 ms (including in 4:4:4 Clear Text mode). See [Region Updates](#region-updates).
- **Low latency.** Across 3 days of daily use (6.2 hours, 700,000 frames) with a Mac host and Windows viewer, median capture-to-display latency at ~2K 144 fps is 8.3 ms (16 ms at 4K HEVC). Viewer decode takes 0.3 ms. See [Benchmarks](#benchmarks).
- **Unrestricted quality.** Native resolution or 4K, up to 144 fps in the UI (higher via CLI), up to 400 Mbit/s. No B-frames, no frame queuing, no jitter buffer.
- **Zero-copy GPU pipeline.** Capture, scaling, color conversion, encoding, decoding, and presentation stay on the GPU using hardware codecs on both ends.
- **Zero-latency cursor.** The host sends cursor shapes only; the viewer draws the local hardware cursor immediately without waiting for video frames.
- **Resilient on Wi-Fi.** Congestion control tracks minimum RTT (queueing delay), ignoring occasional Wi-Fi off-channel spikes. On macOS over Wi-Fi, AWDL can be paused automatically during sessions.
- **No servers, no accounts.** Automatic LAN discovery via UDP broadcast; enter the host password and connect.
- **Single binary.** The Windows build is a single ~18 MB exe using system DLLs only; macOS ships as a single `.app` bundle. Every desktop install works as both viewer and host.

## Region Updates

Traditional remote desktops feed every full screen into the video encoder. Desktops are not movies: dragging a window or scrolling code mostly moves existing pixels, revealing only a narrow strip of new content. Encoding 8.3 million pixels at 4K takes 10–12 ms per frame on a Mac mini M4 hardware encoder, capping full-frame streaming at ~100 fps.

With **Region updates**, the host sends only what changed and where it moved, and the viewer composites the frame on its own GPU canvas:

- **Free motion.** 8×8 blocks are compared with the previous frame to detect moved content (dragged windows, scrolled pages), emitting GPU copy instructions instead of video bits.
- **Compact atlases.** Newly appeared blocks are packed into small hardware-encoded atlas streams (seven tiers from 256×192 to 2560×2048). Blocks stay in consistent slots so subtle animations re-encode only tiny diffs.
- **Inline micro-updates.** Tiny edits such as typing or blinking cursors are sent lossless with LZ4 inline (under 4 KB per packet), bypassing the video encoder.
- **Sharp immediately, lossless when still.** Atlas frames encode at fixed QP 24 and refine to QP 4 once content settles.
- **Adaptive codec & 4:4:4 without slowdown.** Works identically for H.264 and HEVC, 4:2:0 and 4:4:4. For 4:4:4 Clear Text, full chroma is packed inside standard 4:2:0 frames and unpacked on the viewer canvas, keeping frame rates equal to 4:2:0.

Measured on a Mac mini M4 host (4K 3840×2160, 144 Hz display):

| Scenario | Full-frame HEVC | HEVC Region Updates |
|---|---|---|
| Dragging / scrolling (loopback) | ~100 fps (encoder limit) | 139–143 fps |
| Capture → display (Windows viewer) | 15.5 ms | 6.5 ms |
| 4:4:4 Clear Text dragging (loopback) | 72 fps, 17 ms | ~140 fps, 10–11 ms |
| 100 Mbit/s constrained link (4:2:0) | 72 fps, 33 ms | 105–132 fps, 16 ms |

Region updates are enabled by default when controlling a Mac host from Windows, macOS, or a supported browser (and can be toggled under **Quality** in the session menu). Windows hosts currently send full frames. Protocol details are documented in [PROTOCOL.md](PROTOCOL.md).

## Features

| Feature | Description |
|---|---|
| Platforms | Windows ↔ macOS desktop host & viewer; Android, iOS/iPadOS, and Web viewers |
| Discovery | UDP broadcast lists LAN hosts automatically; save passwords for one-click connect |
| Resolution | Defaults to the host's native size (never upscaled); optional cap in Settings |
| Frame rate | 30 / 60 / 90 / 120 / 144 fps in the UI (arbitrary values via CLI) |
| Codec | Auto (prefers HEVC when faster), H.264, HEVC (H.265); optional **4:4:4 Clear Text (Office/Code)** |
| Quality | Smooth / High / Ultra / Original, or Custom 2–400 Mbit/s (compression only; does not change resolution) |
| Multi-display | Tabs in the session window switch displays in place |
| Audio | 48 kHz stereo system audio in 5 ms UDP packets |
| Clipboard | Bidirectional text, image, and on-demand file clipboard sync (direct paste up to 1 GB on macOS) |
| File transfer | Drag-and-drop, **Send files…**, **Download from remote…** folder browser, **Receive copied files**, progress bar with cancel |
| Privacy Screen | Blacks out the host display (or shows a custom image) while the viewer continues normally. Press `Ctrl+Alt+P` (or `⌃⌥P` on Mac) locally to turn off |
| Display Off | Turns off physical host displays using a virtual display while connected; automatically falls back to Privacy Screen if unavailable |
| Super Screen | Consolidates remote windows onto a single virtual display at a chosen size (matching viewer, 2K, 4K, 21:9, 32:9; HiDPI options on Mac) |
| Lock screen & UAC | Installing the Windows system service enables viewing and controlling the lock screen, sign-in screen, UAC prompts, and elevated apps |
| Headless support | Creates a virtual display automatically when no physical monitor is active (Mac built-in; Windows requires the system service) |
| Game Mode | Locks the cursor and sends relative Raw Input movement |
| Key mapping | Customizable modifier mapping between Windows and macOS (default `Ctrl ↔ ⌘`), plus one-click system shortcuts |
| Stats overlay | Live FPS, bitrate, latency, and packet loss in the title bar or fullscreen corner overlay |
| Web viewer | Clientless browser viewer served over HTTPS from any host (`https://<host>:47803/`) using WebCodecs + WebGPU/WebGL |

## Language Support

uulan supports **English** and **Simplified Chinese** across desktop (Windows, macOS), Web, Android, iOS, and installers.

- By default (**System**), uulan follows your operating system or browser language.
- Switch anytime under **Settings → Language / 语言** (changes apply live without restarting).
- Override via environment variable on desktop/CLI: `UULAN_LANG=en` or `UULAN_LANG=zh`.

## Architecture

- `crates/core`: Shared protocol, config, i18n, discovery, file transfer, and viewer session logic (Rust).
- `crates/ui`: Shared desktop main window (Devices, Host, Settings, About) and tray UI built with GPUI.
- `crates/host-core`: Shared host session orchestration, rate control, and region update logic.
- `client`: Desktop executable (`uulan`). Windows viewer (`client/src/win`), Windows host (`client/src/host`), macOS bridge (`client/src/mac`).
- `crates/web` & `crates/web-viewer`: Embedded HTTPS/WebTransport/WebSocket gateway and WebAssembly viewer core + browser UI.
- `crates/mobile-ffi`: C/JNI bindings shared by macOS, iOS, and Android.
- `host`: macOS host & viewer window (`UulanMac`) plus shared Apple core (`UulanAppleCore`) used by iOS.
- `mobile`: Android (Kotlin / Jetpack Compose) and iOS (SwiftUI) viewer apps.
- `installer`: Windows NSIS installer and macOS `.pkg` resources (English & Simplified Chinese).

## Benchmarks

Mac mini M4 host (wired Gigabit) → Windows 11 viewer (Ryzen 9 7845HX + RTX 4060 Laptop), 34 sessions / 6.2 hours / 700,000 frames, active 500 ms windows, HEVC:

| Resolution | FPS | Windows | Encode | Capture → Send | Capture → Display (avg) | Capture → Display (p95) | Decode | Present |
|---|---|---|---|---|---|---|---|---|
| ~2K (1800–2400 w) | 100–144 | 4380 | 4.0 ms | 6.3 ms | 8.3 ms (p90 10.8) | 10.2 ms | 0.30 ms | 0.22 ms |
| 2560–3456 w | 72–100 | 172 | 6.3 ms | 9.7 ms | 12.8 ms (p90 20.2) | 16.6 ms | 0.36 ms | 0.22 ms |
| 4K 3840×2160 | 72–90 | 1189 | 11.9 ms | 13.7 ms | 16.0 ms (p90 21.4) | 20.5 ms | 0.31 ms | 0.19 ms |

Packet loss: 0.31% initial loss; NACK recovered all but 224 frames (0.03%).

## Installation & Usage

### Downloads

Download from [Releases](https://github.com/jizizr/uulan/releases):

- **macOS (14+):** `uulan-macos-arm64.pkg` (Apple silicon) or `uulan-macos-x64.pkg` (Intel). Unsigned with an Apple Developer ID, so on first launch open **System Settings › Privacy & Security** and click **Open Anyway**. Releases use a consistent signing identity so Screen Recording and Accessibility permissions survive updates.
- **Windows (10 / 11 x64):** `uulan-windows-x64-setup.exe`. Installs to `C:\Program Files\uulan` (or another local NTFS drive), adds a firewall rule, and optionally installs the system service, Virtual Display Driver, autostart, and desktop shortcut.
- **Android (8.0+):** `uulan-android-<version>.apk`.
- **iOS / iPadOS (16+):** `uulan-ios-<version>-unsigned.ipa` (install with AltStore, SideStore, Sideloadly, or TrollStore).

### Hosting

1. Open uulan, go to the **Host** tab, and enable **Allow remote control**. Note the device name, IP, and password.
2. **macOS:** Grant **Screen Recording** and **Accessibility** under **System Settings › Privacy & Security**, then reopen uulan.
3. **Windows:** Keep **Lock screen & UAC support (System service)** checked during installation (or click **Install Service** on the Host tab) to enable controlling UAC prompts, lock screens, elevated windows, and virtual displays.
4. Ensure your firewall allows TCP `47800`, UDP `47801` (media), UDP `47802` (discovery), and TCP/UDP `47803` if using the Web viewer.

### Viewing

1. Open the **Devices** tab and click a discovered host (or enter an `IP` or `IP:port` manually).
2. Enter the host password and connect.
3. Use the toolbar or **Control Center** (`Ctrl+Alt+Shift+O` / `⌃⌥⇧O`) to adjust quality, displays, Privacy Screen, Display Off, Super Screen, key mapping, or file transfers.

Shortcuts (hold `Ctrl+Alt+Shift` on Windows, `⌃⌥⇧` on macOS):

| Key | Action |
|---|---|
| `F` | Toggle fullscreen |
| `G` | Toggle Game Mode |
| `O` | Open Control Center |
| `D` | Next display |
| `T` | Toggle floating button in fullscreen |
| `S` | Toggle stats overlay |
| `M` | Minimize window |
| `Q` | Disconnect |

### Web Viewer

1. Enable **Allow web control** on the **Host** tab.
2. Open `https://<host>:47803/` in a modern browser on the same LAN (accept the self-signed certificate prompt on first visit).
3. Select a device and enter its password. You can also control other uulan hosts on the same LAN through this gateway.

See [crates/web/README.md](crates/web/README.md) for browser limitations.

### Command Line

```bash
uulan 192.168.1.20 --password 123456 --res 4k --fps 120 --codec auto
```

Common flags: `--res native|4k|1944p|1800p|2k|1080p|720p`, `--width W --height H`, `--fps N`, `--bitrate KBPS`, `--codec auto|h264|hevc`, `--display ID`, `--no-audio`, `--no-clipboard`, `--cursor-in-video`, `--fullscreen`, `--vsync`, `--discover`, `--headless --seconds N --dump FILE`, `--host --password PW [--port N] [--web]`.

Run `uulan --help` for full usage.

## Building

All desktop platforms build natively using Rust stable plus `rustup target add wasm32-unknown-unknown` (or set `UULAN_NO_WEB=1` to omit the web viewer).

```bash
# macOS (requires Xcode & MetalToolchain)
tools/package-mac.sh
tools/package-mac-pkg.sh

# Windows (PowerShell, MSVC + Windows SDK + optional NSIS 3)
.\tools\package-windows.ps1

# Android (Android SDK/NDK + JDK 17+)
tools/build-android.sh

# iOS (Xcode + XcodeGen)
tools/build-ios.sh

# Workspace tests
cargo test --workspace
```

## Security & Known Limitations

1. **Unencrypted LAN protocol.** Passwords, video, input, clipboard, and file transfers are sent in plaintext. Use only on a trusted local network and never expose ports to the public internet.
2. One viewer session is allowed per host at a time; a new connection replaces the previous one.
3. Clipboard sync supports text, images, and files (not rich text). Direct Finder paste on macOS is capped at 1 GB; use drag-and-drop or file transfer menus for larger batches.
4. On Windows without the system service, secure desktops (lock screen, sign-in, UAC) and elevated windows cannot be controlled.
5. On macOS over Wi-Fi, AWDL may cause periodic spikes if the router uses a 5 GHz channel other than 149 (or 44 outside China/US). Run `tools/awdl-permission.sh` to let uulan pause AWDL automatically during sessions.
6. Release installers are not signed with Apple Developer ID or Windows Authenticode certificates.

## License

MIT — see [LICENSE](LICENSE).

## Community

Thanks to the [LINUX DO](https://linux.do/) community.
