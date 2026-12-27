# uulan

English | [简体中文](README.md)

[![release](https://img.shields.io/github/v/release/jizizr/uulan)](https://github.com/jizizr/uulan/releases/latest)
[![license](https://img.shields.io/github/license/jizizr/uulan)](LICENSE)

uulan is a low-latency remote desktop for local networks supporting Windows ↔ macOS host and viewer control, plus Android, iOS, and browser viewers. Devices connect directly with no relay servers or accounts. The core is written in Rust, with capture, encoding, decoding, and presentation handled on the GPU.

Docs: [Guide](docs/en/guide.md) · [Performance & Architecture](docs/en/performance.md) · [Building & Releases](docs/en/development.md)

![Devices page](docs/images/devices-light.png)

## Benchmarks

Mac mini M4 host, Windows 11 viewer (RTX 4060 Laptop), gigabit Ethernet, HEVC. Across 3 days of daily use (6.2 hours, 700,000 frames), median capture-to-display latency during busy windows:

| Stream resolution | Frame rate | Encode | Capture → Display (median) | Capture → Display (p95) | Decode | Present |
|---|---|---|---|---|---|---|
| ~2K (1800–2400 wide) | 100–144 fps | 4.0 ms | 8.3 ms | 10.2 ms | 0.30 ms | 0.22 ms |
| 4K 3840×2160 | 72–90 fps | 11.9 ms | 16.0 ms | 20.5 ms | 0.31 ms | 0.19 ms |

On a 4K 144 Hz display, dragging windows and scrolling with **Region updates** enabled reach 139–143 fps (vs. ~100 fps full-frame hardware limit), cutting capture-to-display latency from 15.5 ms to 6.5 ms — including in 4:4:4 Clear Text mode. See [Benchmarks](docs/en/performance.md#benchmarks).

## Region Updates

Most desktop screen changes simply shift existing pixels. Full-frame encoding re-processes every pixel on every frame, hitting hardware encoder limits at 4K. Region updates process only what changed.

![Full-frame encoding processes the entire screen each frame; region updates encode only newly revealed areas](docs/images/regions.svg)

The host compares 8×8 pixel blocks against the previous frame and handles each change type separately:

- **Motion** (dragging windows, scrolling): emits copy instructions so the viewer shifts existing pixels in VRAM.
- **New content**: packed into small atlases and hardware-encoded; once content settles, refined at a lower QP.
- **Small edits** (cursor blink, typing): sent lossless inline with LZ4 compression.

When full-frame encoding is more efficient (such as fullscreen video playback), uulan switches back automatically. Region updates combine freely with H.264, HEVC, 4:2:0, and 4:4:4. Currently enabled when controlling macOS hosts from desktop or supported browser viewers; Windows hosts and mobile viewers use full frames. See [Region Updates](docs/en/performance.md#region-updates) for details.

## Features

| | |
|---|---|
| Video | Native resolution up to 144 fps; H.264 / HEVC with optional 4:4:4; 2–400 Mbit/s adaptive bitrate |
| Multi-display | Switch displays live in session; **Super Screen** consolidates all remote windows onto one virtual display at your chosen resolution |
| Second screen | Use a phone, tablet, or another computer as a wireless extended display |
| Privacy | **Privacy Screen** blanks the host display (or shows a custom image), dismissed locally with `Ctrl+Alt+P` (`⌃⌥P` on Mac); **Display Off** turns off physical output |
| Keyboard & mouse | Local zero-latency cursor; Game Mode sends raw relative motion; Ctrl and ⌘ swap automatically between Windows and Mac |
| Clipboard & files | Two-way text, image, and file sync; drag-and-drop transfers and remote file browsing/download |
| Audio | 48 kHz stereo host system audio |
| Lock screen & UAC | With the Windows system service installed, supports lock screen, sign-in screen, and UAC prompts |
| Headless | Automatically creates a virtual display when the host has no usable display attached |
| Web viewer | Control directly from a modern browser using WebCodecs decoding |

See the [Guide](docs/en/guide.md#features) for platform support and details.

## Installation

| Platform | Requirements | Download |
|---|---|---|
| Windows x64 | Windows 10 / 11 | [uulan-windows-x64-setup.exe](https://github.com/jizizr/uulan/releases/latest/download/uulan-windows-x64-setup.exe) |
| macOS (Apple silicon) | macOS 14 | [uulan-macos-arm64.pkg](https://github.com/jizizr/uulan/releases/latest/download/uulan-macos-arm64.pkg) |
| macOS (Intel) | macOS 14 | [uulan-macos-x64.pkg](https://github.com/jizizr/uulan/releases/latest/download/uulan-macos-x64.pkg) |
| Android (viewer only) | Android 8.0 | [APK](https://github.com/jizizr/uulan/releases/tag/android-v0.2.0) |
| iOS / iPadOS (viewer only) | iOS 16 | [Unsigned IPA](https://github.com/jizizr/uulan/releases/tag/ios-v0.2.0), [install guide](docs/en/guide.md#downloads-and-updates) |

Installers do not carry commercial code signatures, so OS prompts will appear on first launch. On Windows, click **More info → Run anyway** in SmartScreen. On macOS, open **System Settings → Privacy & Security** and click **Open Anyway**.

## Usage

1. On the host, open the **Host** tab and enable **Allow remote control**. On macOS, grant **Screen Recording** and **Accessibility** permissions.
2. On the viewer, open the **Devices** tab and choose a discovered device or enter an IP address directly.
3. Enter the password shown on the host's **Host** tab and click **Connect**.

You can also connect directly from the command line:

```bash
uulan 192.168.1.20 --password 123456 --fps 120
```

Default ports: TCP `47800`, UDP `47801` (media), and UDP `47802` (discovery); the web viewer additionally uses TCP and UDP `47803`. See the [Guide](docs/en/guide.md) for shortcuts, CLI flags, and file locations.

> [!WARNING]
> Connections are **unencrypted**. Passwords, video, input, and files are transmitted in plaintext; anyone with the password can control the host and read files accessible to the signed-in user. Use only on a trusted LAN and never expose ports to the public internet.

## Architecture

```
Screen capture → scale & NV12 convert → hardware encode → UDP fragment send → reassemble & NACK → hardware decode → present
```

| | macOS | Windows |
|---|---|---|
| Capture | CGDisplayStream / ScreenCaptureKit | DXGI Desktop Duplication |
| Encode | VideoToolbox | NVENC / AMF / QSV |
| Decode | VideoToolbox | Media Foundation / D3D11VA |
| Present | AVSampleBufferDisplayLayer | D3D11 flip swap chain |

Video, audio, and mouse movement travel over UDP; keyboard, mouse buttons, scroll, and clipboard travel over TCP. Protocol, session logic, and discovery live in `crates/core` and are shared across all platforms. See [Building & Releases](docs/en/development.md#repository-layout) for the codebase structure and [PROTOCOL.md](PROTOCOL.md) for the wire format.
