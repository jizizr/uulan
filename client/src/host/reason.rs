//! Why this PC can't stream, in words for the person at the viewer: sent after a refused
//! HelloAck's status and in T_HOST_ERROR. They sit at the other computer, so this one is "对方电脑".

use windows::core::HRESULT;

/// An error whose text is already written for the viewer (see [`for_viewer`]); the engine
/// (host-core) looks for the same type.
pub use uulan_host_core::ForViewer;

pub fn err(text: impl Into<String>) -> anyhow::Error {
    anyhow::Error::new(ForViewer(text.into()))
}

/// The viewer's text for `e`: its [`ForViewer`] if it has one, else what its HRESULT means,
/// else the technical text in a sentence (`when`: "开始推流时", "推流中途").
pub fn for_viewer(e: &anyhow::Error, when: &str) -> String {
    // downcast_ref also sees contexts; chain() also sees std `source()`s.
    let viewer = e.downcast_ref::<ForViewer>().or_else(|| e.chain().find_map(|c| c.downcast_ref::<ForViewer>()));
    if let Some(f) = viewer {
        return f.0.clone();
    }
    let win = e.downcast_ref::<windows::core::Error>().or_else(|| e.chain().find_map(|c| c.downcast_ref::<windows::core::Error>()));
    if let Some(t) = win.and_then(|w| hresult(w.code())) {
        return t.to_string();
    }
    if uulan_core::i18n::is_en() {
        format!("Remote PC encountered an error {when} ({e:#}). Try reconnecting; if it persists, choose \"About › Export Logs\" on the remote PC and send the logs to the developer.")
    } else {
        format!("对方电脑{when}出错了（{e:#}）。再连一次试试；一直这样的话，在对方电脑上「关于 › 导出日志」，把日志发给开发者")
    }
}

/// HRESULTs that mean the same thing wherever they come from.
fn hresult(code: HRESULT) -> Option<&'static str> {
    use windows::Win32::Graphics::Dxgi::*;
    let tr = uulan_core::i18n::tr;
    Some(match code {
        DXGI_ERROR_DEVICE_REMOVED | DXGI_ERROR_DEVICE_RESET | DXGI_ERROR_DEVICE_HUNG => tr(
            "对方电脑的显卡驱动刚刚重置或更新了，再连一次就好",
            "The remote PC's GPU driver just reset or updated. Please reconnect.",
        ),
        DXGI_ERROR_SESSION_DISCONNECTED => tr(
            "对方电脑的桌面现在不在屏幕上（远程桌面 RDP 断开了，或切换到了别的用户），没有可以抓的画面",
            "The remote desktop session is disconnected (RDP disconnected or switched user), so there is nothing to capture.",
        ),
        DXGI_ERROR_NOT_CURRENTLY_AVAILABLE => tr(
            "对方电脑上同时抓屏的程序太多了（Windows 最多允许 4 个）：关掉其他录屏、直播或远程软件再试",
            "Too many screen capture apps are running on the remote PC (Windows allows at most 4). Close other capture or remote tools and retry.",
        ),
        _ => return None,
    })
}

/// Desktop Duplication refused the monitor (E_ACCESSDENIED, the lock screen, is handled apart).
pub fn duplication(e: windows::core::Error) -> anyhow::Error {
    use windows::Win32::Graphics::Dxgi::DXGI_ERROR_UNSUPPORTED;
    match hresult(e.code()) {
        Some(t) => err(t),
        None if e.code() == DXGI_ERROR_UNSUPPORTED => err(if uulan_core::i18n::is_en() {
            format!(
                "This remote display does not support Windows Desktop Duplication ({}): it may be attached to a different GPU, inside an RDP session, or using an outdated driver.",
                hex(e.code())
            )
        } else {
            format!(
                "对方电脑的这块屏幕不支持 Windows 的桌面抓屏（{}）：显示器接在另一块显卡上、在远程桌面 RDP 会话里，\
                 或显卡驱动太旧；把显示器接到正在用的那块显卡上，或更新显卡驱动",
                hex(e.code())
            )
        }),
        None => err(if uulan_core::i18n::is_en() {
            format!("Remote screen capture failed (Desktop Duplication {}: {})", hex(e.code()), e.message().trim())
        } else {
            format!("对方电脑抓屏失败（Desktop Duplication {}：{}）", hex(e.code()), e.message().trim())
        }),
    }
}

/// Not even a plain D3D11 device on the monitor's adapter (without a GPU video processor the
/// CPU converts, so this is only when Direct3D 11 itself is unavailable).
pub fn no_gpu(adapter: &str, e: &anyhow::Error) -> anyhow::Error {
    err(if uulan_core::i18n::is_en() {
        format!("Remote display adapter ({adapter}) failed to initialize Direct3D 11 ({e:#}). Install or update the GPU driver and retry.")
    } else {
        format!(
            "对方电脑的显示适配器（{adapter}）连 Direct3D 11 都打不开（{e:#}），uulan 抓不了屏：\
             装好或更新显卡驱动再试"
        )
    })
}

pub fn no_encoder() -> &'static str {
    uulan_core::i18n::tr(
        "对方电脑上没有能用的视频编码器：没有显卡的硬件编码器，Windows 自带的 H.264 软件编码器也打不开\
         （精简版或 N 版 Windows 会缺这个组件）；在那台电脑上装「媒体功能包」（Media Feature Pack）后再试",
        "No usable video encoder on the remote PC: neither a GPU hardware encoder nor Windows' built-in H.264 software encoder is available. \
         Install the Media Feature Pack on N/KN editions of Windows and try again.",
    )
}

pub fn encoders_failed(details: &str) -> anyhow::Error {
    err(if uulan_core::i18n::is_en() {
        format!(
            "Remote hardware video encoder failed to open ({details}) and software encoding also failed. \
             The encoder may be busy or the GPU driver may have an issue. Close other recording/remote apps or update the GPU driver."
        )
    } else {
        format!(
            "对方电脑的硬件视频编码器打不开（{details}），换用软件编码也失败了：硬件编码器可能被其他录屏、直播或远程软件占满了，\
             或显卡驱动有问题；关掉那些软件或更新显卡驱动再试"
        )
    })
}

pub fn no_display() -> &'static str {
    uulan_core::i18n::tr(
        "对方电脑没有能抓的显示器：显示器关了、没接好，或 Windows 里没有在用的显示输出",
        "No capturable display on the remote PC: the monitor may be off, disconnected, or inactive.",
    )
}

pub fn no_media_features() -> &'static str {
    uulan_core::i18n::tr(
        "对方电脑的 Windows 缺少媒体功能（N / KN 版系统）：在那台电脑上装「媒体功能包」（Media Feature Pack）后才能被控",
        "The remote Windows PC is missing media features (N / KN edition). Install the Media Feature Pack to enable hosting.",
    )
}

pub fn replaced_while_starting() -> &'static str {
    uulan_core::i18n::tr(
        "另一台设备同时连接了对方电脑，这次连接被顶替了",
        "Another device connected to the remote PC, replacing this session.",
    )
}

pub fn video_thread_died() -> &'static str {
    uulan_core::i18n::tr(
        "对方电脑的 uulan 视频线程意外退出了：再连一次试试；一直这样的话，在对方电脑上「关于 › 导出日志」，把日志发给开发者",
        "The remote PC's video thread exited unexpectedly. Try reconnecting; if it persists, choose \"About › Export Logs\" on the remote PC.",
    )
}

/// The system service takes connections only while the app runs (service.rs).
pub fn app_not_running() -> &'static str {
    uulan_core::i18n::tr(
        "对方电脑上的 uulan 没有在运行（退出了或被结束了）：在那台电脑上打开 uulan 后再连",
        "uulan is not running on the remote PC (closed or terminated). Open uulan there and reconnect.",
    )
}

fn hex(code: HRESULT) -> String {
    format!("0x{:08X}", code.0 as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_the_viewer_text_under_context() {
        uulan_core::i18n::with_lang(uulan_core::i18n::Lang::Zh, || {
            let e = err(no_encoder()).context("encoder").context("setup");
            assert_eq!(for_viewer(&e, "开始推流时"), no_encoder());
            let e = anyhow::Error::new(windows::core::Error::from(windows::Win32::Graphics::Dxgi::DXGI_ERROR_DEVICE_REMOVED))
                .context("Desktop Duplication");
            assert!(for_viewer(&e, "推流中途").contains("显卡驱动"));
            let t = for_viewer(&anyhow::anyhow!("SetInputType (NV12)"), "开始推流时");
            assert!(t.starts_with("对方电脑开始推流时出错了") && t.contains("SetInputType"), "{t}");
        });
        uulan_core::i18n::with_lang(uulan_core::i18n::Lang::En, || {
            let e = err(no_encoder()).context("encoder").context("setup");
            assert_eq!(for_viewer(&e, "while starting the stream"), no_encoder());
            let e = anyhow::Error::new(windows::core::Error::from(windows::Win32::Graphics::Dxgi::DXGI_ERROR_DEVICE_REMOVED))
                .context("Desktop Duplication");
            assert!(for_viewer(&e, "during streaming").contains("GPU driver"));
            let t = for_viewer(&anyhow::anyhow!("SetInputType (NV12)"), "while starting the stream");
            assert!(t.contains("SetInputType"), "{t}");
        });
    }
}
