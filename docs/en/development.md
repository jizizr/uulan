# Building & Releases

English | [简体中文](../development.md)

[← Back to README](../../README_EN.md) · [Guide](guide.md) · [Performance & Architecture](performance.md)

## Repository Layout

- `crates/core`: protocol, config, LAN discovery, and viewer session logic (shared across all platforms).
- `crates/ui`: main window (Devices, Second Screen, Host, Settings, About) and tray icon, built with GPUI.
- `client`: the `uulan` executable. Windows viewer lives in `client/src/win`; Windows host lives in `client/src/host`.
- `crates/mobile-ffi`: C FFI (and JNI for Android) over `crates/core`, shared by macOS, Android, and iOS.
- `host`: macOS host and viewer window (Swift), compiled into a static library and linked by `client/build.rs`. Shared Apple code (protocol, decode, audio, reconnect, localization) lives in `host/Sources/UulanAppleCore`.
- `mobile`: phone and tablet viewers — `mobile/android` (Kotlin / Jetpack Compose) and `mobile/ios` (SwiftUI).
- `installer`: Windows NSIS installer (`installer/uulan.nsi`) and macOS `.pkg` resources (`installer/macos`).

See [PROTOCOL.md](../../PROTOCOL.md) for the wire protocol and [UI_SPEC.md](../../UI_SPEC.md) for session UI conventions.

## Building

All platforms build natively using Rust stable plus `rustup target add wasm32-unknown-unknown` for the web viewer (set `UULAN_NO_WEB=1` to skip the web viewer).

### macOS

Requires Xcode (CI uses Xcode 27.2) and the Metal toolchain (`xcodebuild -downloadComponent MetalToolchain`).

```bash
tools/package-mac.sh       # outputs dist/uulan.app and dist/uulan (pass --intel for x86_64)
tools/package-mac-pkg.sh   # outputs dist/uulan.pkg installer
```

macOS ties Screen Recording and Accessibility permissions to the bundle ID and signing identity. Releases sign with uulan's self-signed `uulan Release Signing` certificate (from CI secrets `MACOS_SIGN_P12` and `MACOS_SIGN_P12_PASSWORD`, or locally from `local/signing/uulan-signing.p12`). Without it, builds fall back to `UULAN_SIGN_ID`, local developer certificates, or ad-hoc signing.

### Windows

Requires Rust MSVC toolchain, Visual Studio Build Tools ("Desktop development with C++" + Windows SDK for `fxc.exe`), and optionally [NSIS 3](https://nsis.sourceforge.io/).

```powershell
.\tools\package-windows.ps1   # outputs dist\uulan.exe and dist\uulan-setup.exe
cargo build --release -p uulan
```

### Android & iOS

```bash
tools/build-android.sh        # Rust libs (NDK), unit tests, debug APK (Android SDK/NDK + JDK 17+)
tools/package-android.sh      # signed dist/uulan-android-<version>.apk
tools/build-ios.sh            # Rust libs, simulator build (Xcode + XcodeGen)
tools/package-ios-ipa.sh      # unsigned dist/uulan-ios-<version>-unsigned.ipa
```

Android releases require a consistent signing key (`~/uulan-android-release.jks` + `.properties`, or CI secrets `ANDROID_KEYSTORE*`). iOS distributes unsigned IPAs.

## Testing & CI

```bash
cargo test --workspace
```

Both languages can be tested explicitly via `UULAN_LANG=en cargo test --workspace` and `UULAN_LANG=zh cargo test --workspace`.

### macOS Local Self-Test

After running `tools/package-mac.sh`:

```bash
tools/selftest-mac.sh [seconds]
```

Runs an isolated loopback host on port `47910` and verifies errors, handshake, keyframes, decoding, resizing, cursor shapes, audio format, replacement, disconnect, cleanup, and median latency. Logs go to `~/Library/Logs/uulan/selftest.log` and `selftest-telemetry.jsonl`.

Use `UULAN_VIRTUAL_DISPLAY=always` to force virtual display creation on a host with a physical monitor attached, and `--screen 3840x2160@150` on a viewer to simulate resolution/scaling.

### Release Versioning & Workflows

Desktop, Android, and iOS release independently from the same repository:

| | Version location | Tag format | Workflow |
|---|---|---|---|
| Desktop (Mac, Windows) | `client/Cargo.toml` | `v1.1.1` | `.github/workflows/build.yml` |
| Android | `mobile/android/version.properties` | `android-v0.2.0` | `.github/workflows/android.yml` |
| iOS | `mobile/ios/project.yml` (`MARKETING_VERSION`) | `ios-v0.2.0` | `.github/workflows/ios.yml` |

Pushes and PRs trigger only the workflows affected by changed paths.
