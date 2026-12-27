//! Tray (Windows) / menu bar (macOS) icon: open the window, toggle hosting, copy address and
//! password, end the current session, quit; and download a newer version when there is one.

use crate::state::{AppState, Msg, TrayCmd};
use gpui_kit::*;
use tray_icon::menu::{CheckMenuItem, Menu, MenuEvent, MenuItem, PredefinedMenuItem};
use tray_icon::{Icon, MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};

fn icon(badge: bool) -> Option<Icon> {
    // macOS menu bar: a monochrome template image (tinted by the system), 2x for Retina.
    #[cfg(target_os = "macos")]
    let (size, px) = (36, crate::icon::template_rgba(36, badge));
    #[cfg(not(target_os = "macos"))]
    let (size, px) = (32, crate::icon::rgba(32, badge));
    Icon::from_rgba(px, size, size).ok()
}

pub fn install(state: &Entity<AppState>, cx: &mut App) {
    let s = state.read(cx);
    let host_supported = s.host_supported();
    let tx = s.sender();

    let tr = uulan_core::i18n::tr;
    let show = MenuItem::new(tr("打开 uulan", "Open uulan"), true, None);
    let host = CheckMenuItem::new(tr("允许被控", "Allow remote control"), host_supported, s.host_on, None);
    let copy = MenuItem::new(tr("复制本机地址和密码", "Copy address and password"), host_supported, None);
    let disconnect = MenuItem::new(tr("断开当前会话", "Disconnect session"), false, None);
    let quit = MenuItem::new(tr("退出 uulan", "Quit uulan"), true, None);
    // On top of the menu while the host lacks something that breaks everyday use (Windows: no
    // system service, not run as administrator); opens 本机, which says what to do.
    let warning = MenuItem::new("", true, None);
    // Right under 打开 uulan while a newer version is offered (AppState::update_offer).
    let update = MenuItem::new("", true, None);
    let menu = Menu::new();
    let sep1 = PredefinedMenuItem::separator();
    let sep2 = PredefinedMenuItem::separator();
    if menu.append_items(&[&show, &sep1, &host, &copy, &disconnect, &sep2, &quit]).is_err() {
        return;
    }
    let builder = TrayIconBuilder::new()
        .with_menu(Box::new(menu.clone()))
        // macOS: a menu bar item opens its menu on click; Windows: left click opens the window.
        .with_menu_on_left_click(cfg!(target_os = "macos"))
        .with_tooltip("uulan");
    #[cfg(target_os = "macos")]
    let builder = builder.with_icon_templated(icon(false).expect("tray icon"));
    #[cfg(not(target_os = "macos"))]
    let builder = builder.with_icon(icon(false).expect("tray icon"));
    let tray = match builder.build() {
        Ok(t) => t,
        Err(e) => {
            eprintln!("tray icon: {e}");
            return;
        }
    };

    let ids = [
        (show.id().clone(), TrayCmd::ShowWindow),
        (warning.id().clone(), TrayCmd::ShowHost),
        (update.id().clone(), TrayCmd::OpenUpdate),
        (host.id().clone(), TrayCmd::ToggleHost),
        (copy.id().clone(), TrayCmd::CopyHostInfo),
        (disconnect.id().clone(), TrayCmd::Disconnect),
        (quit.id().clone(), TrayCmd::Quit),
    ];
    let menu_tx = tx.clone();
    MenuEvent::set_event_handler(Some(std::sync::Arc::new(move |e: MenuEvent| {
        if let Some((_, c)) = ids.iter().find(|(id, _)| *id == e.id) {
            let _ = menu_tx.unbounded_send(Msg::Tray(*c));
        }
    })));
    TrayIconEvent::set_event_handler(Some(move |e: TrayIconEvent| match e {
        TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. }
        | TrayIconEvent::DoubleClick { button: MouseButton::Left, .. } => {
            let _ = tx.unbounded_send(Msg::Tray(TrayCmd::ShowWindow));
        }
        _ => {}
    }));

    // Keep the menu in step with the state; the tray lives as long as this observer.
    let mut badge = false;
    let mut warned: Option<&'static str> = None;
    let mut offered: Option<String> = None;
    let mut several = false;
    let mut ends_screen = false;
    let mut last_lang = uulan_core::i18n::lang();
    cx.observe(state, move |state, cx| {
        let s = state.read(cx);
        let cur_lang = uulan_core::i18n::lang();
        let lang_changed = cur_lang != last_lang;
        if lang_changed {
            last_lang = cur_lang;
            let tr = uulan_core::i18n::tr;
            show.set_text(tr("打开 uulan", "Open uulan"));
            host.set_text(tr("允许被控", "Allow remote control"));
            copy.set_text(tr("复制本机地址和密码", "Copy address and password"));
            quit.set_text(tr("退出 uulan", "Quit uulan"));
        }
        let offer = s.update_offer().map(|u| u.label());
        if offer != offered || lang_changed {
            if offered.is_some() {
                let _ = menu.remove(&update);
            }
            if let Some(v) = &offer {
                let text = if uulan_core::i18n::is_en() {
                    format!("Update to {v}…")
                } else {
                    format!("更新到 {v}…")
                };
                update.set_text(text);
                let at = menu.items().iter().position(|i| i.id() == show.id()).map_or(0, |i| i + 1);
                let _ = menu.insert(&update, at);
            }
            offered = offer;
        }
        let warn = s.host_warning().map(|w| w.short);
        if warn != warned || lang_changed {
            if warned.is_some() {
                let _ = menu.remove(&warning);
            }
            if let Some(t) = warn {
                warning.set_text(format!("⚠ {t}…"));
                let _ = menu.insert(&warning, 0);
            }
            warned = warn;
        }
        host.set_checked(s.host_on);
        disconnect.set_enabled(!s.running.is_empty() || s.host_peer.is_some());
        let now_several = s.running.len() > 1;
        let screen = !now_several && (s.running.iter().any(|r| r.second_screen) || s.running.is_empty() && s.second_screen().is_some());
        if now_several != several || screen != ends_screen || lang_changed {
            several = now_several;
            ends_screen = screen;
            let tr = uulan_core::i18n::tr;
            disconnect.set_text(if screen {
                tr("结束副屏", "End second screen")
            } else if several {
                tr("断开全部会话", "Disconnect all sessions")
            } else {
                tr("断开当前会话", "Disconnect session")
            });
        }
        let controlled = s.host_peer.is_some();
        let en = uulan_core::i18n::is_en();
        let tip = match (s.running.as_slice(), &s.host_peer) {
            ([r], _) => format!("uulan · {}", r.doing()),
            ([_, ..], _) if en => format!("uulan · Connected to {} devices", s.running.len()),
            ([_, ..], _) => format!("uulan · 正在连着 {} 台设备", s.running.len()),
            ([], Some(p)) => match &p.second_screen {
                Some(d) => format!("uulan · {}", uulan_core::second_screen::shown_text(d)),
                None if en => format!("uulan · Controlled by {}", p.text),
                None => format!("uulan · 被控中 {}", p.text),
            },
            ([], None) if s.host_on => uulan_core::i18n::tr("uulan · 允许被控", "uulan · Ready for connections").to_string(),
            _ => "uulan".to_string(),
        };
        let tip = match warn {
            Some(w) => format!("{tip}\n⚠ {w}"),
            None => tip,
        };
        let _ = tray.set_tooltip(Some(tip));
        if controlled != badge {
            badge = controlled;
            #[cfg(target_os = "macos")]
            let _ = tray.set_icon_templated(icon(badge));
            #[cfg(not(target_os = "macos"))]
            let _ = tray.set_icon(icon(badge));
        }
    })
    .detach();
}
