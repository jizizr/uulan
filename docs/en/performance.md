# Performance & Architecture

English | [简体中文](../performance.md)

[← Back to README](../../README_EN.md) · [Guide](guide.md) · [Building & Releases](development.md)

## Highlights

- **Region updates: full 144 Hz dragging and scrolling at 4K.** Only changed areas of the screen are encoded; moved regions (dragged windows, scrolled pages) are sent as lightweight block-copy instructions. On a Mac mini M4 host at 4K, dragging and scrolling jump from the ~100 fps full-frame hardware encoder limit to 139–143 fps, dropping capture-to-display latency from 15.5 ms to 6.5 ms — including in 4:4:4 Clear Text mode.
- **Low latency.** Across 3 days of daily use (6.2 hours, 700,000 frames) with a Mac host and Windows viewer, median capture-to-display latency at ~2K 144 fps is 8.3 ms (16 ms at 4K HEVC). Viewer decode takes 0.3 ms.
- **Unrestricted quality.** Native resolution or 4K, up to 144 fps in the UI (higher via CLI), up to 400 Mbit/s. No B-frames, no frame queuing, no jitter buffer.
- **Zero-copy GPU pipeline.** Capture, scaling, color conversion, encoding, decoding, and presentation stay on the GPU using hardware codecs on both ends.
- **Zero-latency cursor.** The host sends cursor shapes only; the viewer renders the local hardware cursor immediately without waiting for video frames.
- **Resilient on Wi-Fi.** Congestion control tracks minimum RTT (queueing delay) rather than spikes from brief Wi-Fi off-channel excursions. On macOS, AWDL can be paused automatically during Wi-Fi sessions.
- **No servers, no accounts.** UDP broadcast discovers LAN hosts automatically.
- **Single binary.** The Windows build is a single ~18 MB exe using system DLLs only; macOS ships as a single `.app` bundle.

## Region Updates

Traditional remote desktops encode the entire screen every frame. Desktops are not movies: dragging a window or scrolling code mostly shifts existing pixels and reveals only a narrow strip of new content. Encoding 8.3 million pixels at 4K takes 10–12 ms per frame on a Mac mini M4 hardware encoder, capping full-frame streaming at ~100 fps.

With **Region updates**, the host sends only what changed and where it moved, and the viewer composites the frame on its own GPU canvas:

- **Free motion.** 8×8 blocks are compared against the previous frame to detect moved content and emit GPU copy commands instead of video bits.
- **Compact atlases.** Newly appeared blocks are packed into small hardware-encoded atlas streams (seven tiers from 256×192 to 2560×2048). Blocks stay in consistent slots so subtle animations re-encode only tiny diffs.
- **Inline micro-updates.** Tiny edits such as typing or blinking cursors are sent lossless inline with LZ4 (under 4 KB per packet), bypassing the video encoder.
- **Sharp immediately, lossless when still.** Atlas frames encode at fixed QP 24 and refine to QP 4 once content settles.
- **Throughput-aware scheduling.** The host continuously models encoder fixed overhead and per-pixel cost to submit the next frame just as the previous one finishes.
- **Automatic fallback.** When full-frame encoding is cheaper (e.g., fullscreen video), uulan switches back automatically.
- **4:4:4 without slowdown.** Full chroma is packed inside standard 4:2:0 frames and unpacked on the viewer canvas, keeping frame rates equal to 4:2:0 for both H.264 and HEVC.

Measured on a Mac mini M4 host (4K 3840×2160, 144 Hz display):

| Scenario | Full-frame HEVC | HEVC Region Updates |
|---|---|---|
| Dragging / scrolling (loopback) | ~100 fps (encoder limit) | 139–143 fps |
| Capture → display (Windows viewer) | 15.5 ms | 6.5 ms |
| 4:4:4 Clear Text dragging (loopback) | 72 fps, 17 ms | ~140 fps, 10–11 ms |
| 100 Mbit/s constrained link (4:2:0) | 72 fps, 33 ms | 105–132 fps, 16 ms |

H.264 full-frame encoding is slower (~20 ms/frame at 4K), widening the gap (Windows viewer, scrolling text):

| | Frame rate | Capture → display | Bitrate |
|---|---|---|---|
| Full-frame H.264 | 30 fps | 25 ms | 20 Mbit/s |
| H.264 Region Updates | 144 fps | 8 ms | 27–28 Mbit/s |
| H.264 Region Updates, 4:4:4 | 144 fps | 9–11 ms | 47–57 Mbit/s |

Region updates are enabled by default when controlling a Mac host from Windows or macOS (toggleable under **Quality** in the session menu). Initiated by [@EdwinHu-OvO](https://github.com/EdwinHu-OvO) ([#22](https://github.com/jizizr/uulan/pull/22), [#26](https://github.com/jizizr/uulan/pull/26)). Protocol details: [PROTOCOL.md](../../PROTOCOL.md).

## Pipeline

```
Host                                                                            Viewer
Capture ─► GPU scale/NV12 ─► HW encode ─► paced UDP send ─► reassemble + NACK ─► HW decode ─► GPU scale/color ─► present
 Mac  CoreGraphics / SCK      VideoToolbox                                        Win  MF / built-in D3D11VA, flip swap chain
 Win  DXGI Duplication        NVENC / AMF / QSV (MF)                              Mac  VideoToolbox, AVSampleBufferDisplayLayer

System audio (Core Audio / SCK / WASAPI loopback) ──► UDP ─────────────────────► WASAPI / AVAudioEngine
Input injection (CGEvent / SendInput) ◄── TCP: keys, buttons, scroll, clip   UDP: pointer/relative ◄── hooks, Raw Input
Cursor shape ───────────────────────────► TCP ─────────────────────────────────► local hardware cursor
```

## Optimizations

### Capture
- **macOS:** Uses `CGDisplayStream` direct NV12 (or `444v` for 4:4:4) when refresh rate and target FPS exceed 60. `UULAN_CAPTURE=rgb10` switches to 10-bit RGB with ordered Metal dithering; `UULAN_CAPTURE=sck` forces ScreenCaptureKit. On macOS 14.2+, Core Audio captures system audio separately at high refresh rates (`UULAN_AUDIO=sck` forces SCK audio).
- **Windows:** DXGI Desktop Duplication with a D3D11 video processor doing scaling and BGRA → NV12 (BT.709 limited) in one pass, feeding the hardware encoder directly. Falls back to CPU conversion and Windows' built-in H.264 software encoder (~1080p cap) when no GPU driver or hardware encoder is available (`UULAN_SOFTWARE_ENCODE=1` forces it).

### Encode
- Real-time mode, zero reordering, no B-frames, `MaxFrameDelayCount = 0`.
- Always encodes the latest frame: when the encoder is busy, newer captures replace queued ones.
- GOP length of 60,000 frames (keyframes only at startup or unrecoverable loss); peak bitrate capped at 1.35× average (0.5 s window).

### Transport
- Video and audio travel over UDP marked DSCP EF (WMM voice/video queue); control, keys, and clipboard use TCP.
- Selective NACK retransmission (at most once per fragment per RTT); no FEC needed on low-RTT LANs.
- Large frames (0.5–2 MB) are paced at 100–900 Mbit/s to prevent switch/AP buffer drops. Pacing drops by 30% only when large frames lose packets while small frames do not.
- Every UDP packet must carry the active session token and match the authenticated TCP peer IP.

### Adaptive Bitrate, FPS, and Resolution
- Evaluates every 1 s using 500 ms viewer telemetry (immediate drop on severe queueing).
- Tracks **minimum RTT** per 50 ms ping window so transient Wi-Fi spikes do not trigger false throttling.
- Drops bitrate by 30% immediately when queueing exceeds 40 ms or heavy loss occurs; recovers +25% after 10 s clean.
- Adjusts FPS directly to measured encoder throughput when encoder-bound; scales resolution to 0.75× / 0.5× only when bitrate hits floor and remains congested.

### Decode & Present
- **Windows:** Media Foundation hardware decode, or built-in D3D11VA HEVC decoder when HEVC Video Extensions are absent. Flip-model swap chain with tearing allowed in fullscreen.
- **macOS:** VideoToolbox hardware decode directly to `AVSampleBufferDisplayLayer` with no timebase delay.
- Zero jitter buffer on all platforms.

## Benchmarks

### Test Environment
- Mac: Mac mini (M4), macOS 27, gigabit Ethernet + Wi-Fi.
- PC: Ryzen 9 7845HX + RTX 4060 Laptop, Windows 11, gigabit Ethernet (behind a separate router / NAT).

### Mac Host → Windows Viewer (3 days daily use)
34 sessions, 6.2 hours, 700,000 frames, wired Mac (median min RTT 1.7 ms), busy 0.5 s windows, HEVC:

| Stream resolution | Frame rate | Windows | Encode | Capture → Send | Capture → Display (median) | Capture → Display (p95) | Decode | Present |
|---|---|---|---|---|---|---|---|---|
| ~2K (1800–2400 wide) | 100–144 | 4380 | 4.0 ms | 6.3 ms | 8.3 ms (p90 10.8) | 10.2 ms | 0.30 ms | 0.22 ms |
| 2560–3456 wide | 72–100 | 172 | 6.3 ms | 9.7 ms | 12.8 ms (p90 20.2) | 16.6 ms | 0.36 ms | 0.22 ms |
| 4K 3840×2160 | 72–90 | 1189 | 11.9 ms | 13.7 ms | 16.0 ms (p90 21.4) | 20.5 ms | 0.31 ms | 0.19 ms |

Packet loss: 0.31% initial loss; NACK recovered all but 224 frames (0.03%), with 156 keyframe requests total.

### Encoding Time (Mac mini M4 loopback)

| Resolution / Codec | Per frame |
|---|---|
| 1080p H.264 | ~8.5 ms |
| 1080p HEVC | ~5 ms |
| 1440p H.264 | ~9.3 ms |
| 1440p HEVC | ~7 ms |
| 4K H.264 | ~23 ms |
| 4K HEVC | ~10.5 ms |

On NVIDIA (RTX 4060 Laptop): 1440p H.264 3.0 ms / HEVC 3.9 ms; 4K H.264 5.3 ms / HEVC 4.7 ms.
