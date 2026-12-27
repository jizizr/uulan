# Guide

English | [简体中文](../guide.md)

[← Back to README](../../README_EN.md) · [Performance & Architecture](performance.md) · [Building & Releases](development.md)

## Features

| Feature | Description |
|---|---|
| Direction | Windows ↔ macOS mutual control; the same binary works as both viewer and host |
| Discovery | UDP broadcast lists LAN devices automatically; save passwords for one-click connect |
| Resolution | Defaults to the host's native size (scaled down if the window is smaller, never upscaled). If host encoding is slow, set a **Max stream resolution** cap in Settings |
| Frame rate | 30 / 60 / 90 / 120 / 144 fps in the UI; arbitrary values via CLI |
| Codec | Auto (prefers HEVC unless slower than H.264 on the host), H.264, HEVC; optional **4:4:4 Clear Text (Office/Code)** mode (requires hardware support) |
| Quality | Smooth / High / Ultra / Original, or Custom 2–400 Mbit/s. Controls compression only, not resolution (approx. 40 / 80 / 150 / 300 Mbit/s at 4K 120 fps) |
| Multi-display | One tab per remote display in the session window to switch in place |
| Second screen | Turn a phone, tablet, or another computer into an extended display; drag windows onto it while using the main computer's keyboard and mouse. See [Second Screen](#second-screen) |
| Audio | Host system audio, 48 kHz stereo, 5 ms packets |
| Clipboard | Bidirectional text (with newline conversion) and image sync; bidirectional virtual file clipboard allowing direct Paste in Explorer / Finder (streaming on Windows, deferred pull on macOS up to 1 GB per direct paste) |
| File transfer | Drag into the session window or use **Tools › Send Files…**; **Tools › Download from Remote…** browses remote folders; **Tools › Receive Copied Files** pulls clipboard files. Supports folders, saved to Downloads (configurable in Settings), with live progress/speed/ETA bar and cancellation |
| Privacy Screen | Blanks the host display (or shows a custom image set in Settings or **Security › Privacy Screen Image**) and hides the local cursor while the viewer works normally (Windows 10 2004+, macOS). With the Windows system service installed, IME popups, touch keyboard, and Alt+Tab are also covered. Local users can press `Ctrl+Alt+P` (`⌃⌥P` on Mac) to turn it off |
| Display Off | Turns off physical monitor output on the host while streaming continues (Windows switches to a virtual display via the system service; macOS blanks to black with Privacy Screen). Falls back to Privacy Screen if unavailable |
| Super Screen | Consolidates all remote windows onto one virtual display at your chosen size (Match local, 2K, 4K, 21:9, 32:9; HiDPI options for 4K/32:9 on macOS) while blanking physical displays. Toggle again to restore the original layout |
| Lock screen & UAC | With the Windows system service installed, lock screens, sign-in screens, and UAC prompts can be viewed and controlled |
| Headless | When the host has no usable display attached, creates a virtual display matching the viewer's resolution (macOS; Windows requires the system service) |
| Game Mode | Locks the cursor in the window and sends raw relative motion (Raw Input) |
| Key mapping | Customizable 1-to-1 mapping between Ctrl / Alt / Win and ⌘ / ⌥ / ⌃ (defaults to Ctrl ↔ ⌘); one-click combo actions for ⌘Tab, Spotlight, ⌘⌥Esc, Win+Tab, Ctrl+Shift+Esc, etc. |
| Stats | Live FPS, bitrate, latency, and packet loss in the title bar (window mode) or a click-through translucent overlay (fullscreen) |
| Web viewer | Control directly from a phone or desktop browser without installing uulan, using WebCodecs hardware decode. See [Web Viewer](#web-viewer) |

## Downloads and Updates

Download from [Releases](https://github.com/jizizr/uulan/releases):

- `uulan-macos-arm64.pkg` (Apple silicon), `uulan-macos-x64.pkg` (Intel): macOS 14+. Used for both installation and **updates** (quits running uulan, installs to `/Applications`, and relaunches). Because it is not signed with an Apple Developer ID, open **System Settings → Privacy & Security** and click **Open Anyway** on first launch. Releases share a consistent self-signed certificate so Screen Recording and Accessibility permissions persist across updates.
- `uulan-windows-x64-setup.exe`: Windows 10 / 11 x64 installer. Defaults to `C:\Program Files\uulan` (or any local NTFS drive). Installs the system service, Virtual Display Driver, autostart, desktop shortcut, and a Private/Domain firewall rule. Updates preserve settings and selections; uninstalling via **Settings → Apps** removes the service and driver while keeping `%APPDATA%\uulan`. If SmartScreen warns, click **More info → Run anyway**.

Mobile viewer apps are released separately under `uulan Android` / `uulan iOS` tags:

- `uulan-android-<version>.apk`: Android 8.0+. Allow "Install unknown apps" on first install; update by installing a newer APK over it.
- `uulan-ios-<version>-unsigned.ipa`: iOS / iPadOS 16+, unsigned. Install via AltStore, SideStore, Sideloadly (7-day re-signing with a free Apple ID), or TrollStore.

**Update checks:** Each app checks GitHub releases in the background (desktop: 30s after launch, then every 6h; mobile: on launch/foreground, at most every 12h). Desktop apps offer one-click **Update Now** with SHA-256 verification.

## Host Setup

1. Open uulan, go to the **Host** tab, and enable **Allow remote control**. Device name, IP, and password appear on this page.
2. **macOS:** Grant **Screen Recording** and **Accessibility** in **System Settings → Privacy & Security** (reopen uulan after enabling Screen Recording). Without Accessibility, viewers can watch but not control.
3. **Windows:** Keep **Lock screen & UAC support (System service)** checked during installation (or click **Install Service** on the Host tab). This enables controlling lock screens, sign-in screens, UAC prompts, elevated windows, Display Off, headless virtual displays, and covering IME candidates under Privacy Screen.
4. Allow TCP `47800`, UDP `47801` (media), UDP `47802` (discovery), and TCP/UDP `47803` (if using the Web viewer) through your firewall.

Closing the main window keeps uulan running in the menu bar / system tray (configurable under **Settings → App**). While hosted, idle screen sleep is inhibited and restored afterward. If a Mac or Windows host (with the system service) has no usable displays attached, it automatically creates a temporary virtual display matching the viewer's resolution and removes it 15 seconds after disconnect.

On Windows, uulan bundles the open-source [Virtual Display Driver](https://github.com/VirtualDrivers/Virtual-Display-Driver) (MIT, signed by SignPath Foundation). If another copy is already installed, uulan borrows it temporarily without modifying its settings.

### Windows System Service

Standard Windows processes cannot access secure desktops (lock screen, sign-in, UAC) or inject input into elevated windows. Installing the system service lifts these restrictions:

- Registers an auto-start `uulan` service, adds the firewall rule, and installs the Virtual Display Driver.
- Runs the host process as `SYSTEM` in the active console session, automatically following desktop switches.
- Reads the signed-in user's `config.json` and copies it to `%ProgramData%\uulan\host.json` (SYSTEM/Admin readable only) for pre-login access.
- Quitting uulan immediately ends the active session and refuses new connections until uulan is reopened (except at the pre-login screen).
- Logs live in `%ProgramData%\uulan\service.log` and `system-host.log`.

## Viewer Usage

1. The **Devices** tab lists discovered LAN hosts automatically, or enter an `IP` / `IP:port` manually.
2. Enter the host password, select frame rate, quality, and codec, and click **Connect**.
3. Use the title bar buttons (window mode) or the edge floating button (fullscreen) to open the **Control Center**. Changes made mid-session reconnect in place (~0.3s) and save immediately.

Shortcuts (hold `Ctrl+Alt+Shift` on Windows, `⌃⌥⇧` on macOS):

| Key | Action |
|---|---|
| `F` | Toggle fullscreen |
| `G` | Toggle Game Mode (locks cursor, raw relative input) |
| `O` | Open Control Center |
| `D` | Next remote display |
| `T` | Toggle floating button in fullscreen (hide along with stats for lowest latency; auto-hidden in Game Mode) |
| `S` | Toggle stats overlay |
| `M` | Minimize window |
| `Q` | Disconnect |

When controlling a Mac from Windows, Ctrl and Win swap by default (Ctrl → ⌘, Win → ⌃, Alt → ⌥). Customize under **Settings › Key Mapping** or the session **Input** menu.

## Web Viewer

1. On the host's **Host** tab, enable **Allow web control** (off by default). The URL is usually `https://<host>:47803/`.
2. Open it in a modern browser on the same LAN and accept the self-signed certificate prompt on first visit.
3. Select a device and enter its password. You can also connect to other uulan hosts on the same LAN through this host.

On phones, touch works as a trackpad or direct tap, with two-finger zoom and scroll. On iOS, **Share → Add to Home Screen** opens fullscreen. See [crates/web/README.md](../../crates/web/README.md) for browser limitations.

## Second Screen

Turn a phone, tablet, or another computer into an extended display for your main computer. **Start from the device that will act as the screen; the main computer keeps the keyboard and mouse.**

1. Enable **Allow remote control** on the main computer (Mac or Windows). On Windows, install the [system service](#windows-system-service) and its Virtual Display Driver; the **Second Screen** tab shows anything missing.
2. On the secondary device:
   - **Phone / tablet:** tap the main computer and choose **Second Screen**.
   - **Computer:** open the **Second Screen** tab, switch to **Use this computer as a screen**, and click **Start** beside the main computer.
   - Enter the main computer's password on first connection.
3. An arrow marks the edge where the main computer's pointer enters — move the pointer across to reach the screen.

By default, the second screen is view-only so stray taps do not disturb the main computer. Tap the screen (mobile) or open the **Control Center** (desktop) to enable touch/input, reposition the display, adjust text size, or rotate. Ending from either side removes the screen immediately; unexpected disconnects keep it for 15 seconds to allow reconnection.

## Command Line

Passing arguments launches a session directly without opening the main window:

```bash
uulan 192.168.1.20 --password 123456 --res 4k --fps 120 --codec auto
```

Common flags: `--res native|4k|1944p|1800p|2k|1080p|720p`, `--width W --height H`, `--fps N`, `--bitrate KBPS`, `--codec auto|h264|hevc`, `--display ID`, `--no-audio`, `--no-clipboard`, `--cursor-in-video`, `--fullscreen`, `--vsync`, `--second-screen`, `--discover`, `--headless --seconds N --dump FILE`. Run `uulan --help` for the full list.

Other commands:

- `uulan --host --password PW [--port N] [--web]`: headless host mode.
- `uulan --selftest [seconds]`: macOS local loopback self-test.
- `uulan --install-service` / `uulan --uninstall-service`: Windows system service management (elevated).
- `uulan-windows-x64-setup.exe /S [/D=D:\uulan]`: silent Windows install/update.

## File Locations

| | macOS | Windows |
|---|---|---|
| Binary | `/Applications/uulan.app` | `C:\Program Files\uulan\` (or chosen folder) |
| Config | `~/Library/Application Support/uulan/config.json` | `%APPDATA%\uulan\config.json` |
| Second screen layout | `~/Library/Application Support/uulan/second-screens.json` | `%APPDATA%\uulan\second-screens.json` (service: `%ProgramData%\uulan\`) |
| Logs | `~/Library/Logs/uulan/host.log` | `%APPDATA%\uulan\host.log`, `client.log` (service: `%ProgramData%\uulan\`) |
| Received files | `~/Downloads` (or configured folder) | Downloads folder (service pre-login: `C:\Users\Public\Downloads`) |
| Telemetry | `~/Library/Logs/uulan/telemetry.jsonl` | None |

## Limitations and Known Issues

1. **Unencrypted.** Passwords, video, input, clipboard, and files travel in plaintext. Saved passwords are stored in plaintext in `config.json`. Only use on trusted LANs and never expose ports publicly.
2. Only one viewer session is supported per host at a time; a new connection replaces the previous one. A second screen counts as that session and does not carry host audio.
3. Clipboard sync supports text, images, and files (not rich text). On macOS, Finder waits for the full batch before completing a deferred paste, so direct clipboard pastes above 1 GB are skipped — use drag-and-drop or the file transfer menu instead.
4. Without the Windows system service, secure desktops (lock screen, sign-in, UAC) and elevated windows cannot be controlled, and IME popups/touch keyboard float above Privacy Screen.
5. Built-in HEVC decoding covers uulan's Annex B Main 8-bit 4:2:0 and Range Extensions 8-bit 4:4:4 streams with no B-frames. Media Foundation is preferred when the HEVC Video Extensions are installed (`UULAN_FORCE_D3D11VA=1` forces the built-in decoder).
6. **Periodic Wi-Fi stutter on macOS (AWDL).** If your 5 GHz router is not on channel 149 (China/US; 44 elsewhere), macOS leaves the channel briefly every 524 ms for AWDL. Run `tools/awdl-permission.sh` once (`--remove` to undo) to let uulan pause AWDL automatically during Wi-Fi sessions.
7. Intel Macs vary in per-frame QP support; the host probes encoders on startup and picks H.264 region updates when HEVC cannot support per-frame QP. Maximum frame size on macOS is 4096×2304. Include `uulan --host-probe` output when reporting encoder issues.
8. Release macOS packages are not notarized or signed with an Apple Developer ID, so the first launch requires clicking **Open Anyway** in **Privacy & Security**.
