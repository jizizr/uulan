//! macOS only: the app menu (uulan / 远程 / 窗口) and the Dock icon, which is shown while a
//! window is open (the main window or a session) and hidden when uulan is only in the menu
//! bar, like the old Swift host.

use crate::state::AppState;
use gpui_kit::*;

actions!(
    uulan,
    [
        OpenMain,
        HideApp,
        HideOthers,
        ShowAll,
        Quit,
        CloseWindow,
        Minimize,
        SessionFullscreen,
        SessionGame,
        SessionSwap,
        SessionStats,
        SessionNextDisplay,
        SessionToolbar,
        SessionMenu,
        SessionRefresh,
        SessionMinimize,
        SessionDisconnect,
    ]
);

pub fn install(state: &Entity<AppState>, cx: &mut App) {
    cx.bind_keys([
        KeyBinding::new("cmd-q", Quit, None),
        KeyBinding::new("cmd-h", HideApp, None),
        KeyBinding::new("alt-cmd-h", HideOthers, None),
        KeyBinding::new("cmd-w", CloseWindow, None),
        KeyBinding::new("cmd-m", Minimize, None),
        KeyBinding::new("cmd-0", OpenMain, None),
        // The same keys as inside the session window (handled there by the viewer itself;
        // GPUI only fires these when a GPUI window is focused or clicked from the app menu).
        KeyBinding::new("ctrl-alt-shift-f", SessionFullscreen, None),
        KeyBinding::new("ctrl-alt-shift-g", SessionGame, None),
        KeyBinding::new("ctrl-alt-shift-o", SessionMenu, None),
        KeyBinding::new("ctrl-alt-shift-t", SessionToolbar, None),
        KeyBinding::new("ctrl-alt-shift-s", SessionStats, None),
        KeyBinding::new("ctrl-alt-shift-d", SessionNextDisplay, None),
        KeyBinding::new("ctrl-alt-shift-m", SessionMinimize, None),
        KeyBinding::new("ctrl-alt-shift-q", SessionDisconnect, None),
    ]);

    let st = state.clone();
    cx.on_action(move |_: &OpenMain, cx| crate::view::open_main_window(&st, cx));
    cx.on_action(|_: &HideApp, cx| cx.hide());
    cx.on_action(|_: &HideOthers, cx| cx.hide_other_apps());
    cx.on_action(|_: &ShowAll, cx| cx.unhide_other_apps());
    let st = state.clone();
    cx.on_action(move |_: &Quit, cx| st.update(cx, |s, cx| s.quit(cx)));
    // With a GPUI window in front these go to it; with a session window in front, to the viewer.
    cx.on_action(|_: &CloseWindow, cx| {
        if let Some(w) = cx.active_window() {
            let _ = w.update(cx, |_, window, _| window.remove_window());
        } else {
            session(cx, "close");
        }
    });
    cx.on_action(|_: &Minimize, cx| {
        if let Some(w) = cx.active_window() {
            let _ = w.update(cx, |_, window, _| window.minimize_window());
        } else {
            session(cx, "minimize");
        }
    });
    cx.on_action(|_: &SessionFullscreen, cx| session(cx, "fullscreen"));
    cx.on_action(|_: &SessionGame, cx| session(cx, "game"));
    cx.on_action(|_: &SessionSwap, cx| session(cx, "swap"));
    cx.on_action(|_: &SessionStats, cx| session(cx, "stats"));
    cx.on_action(|_: &SessionNextDisplay, cx| session(cx, "next_display"));
    cx.on_action(|_: &SessionToolbar, cx| session(cx, "toolbar"));
    cx.on_action(|_: &SessionMenu, cx| session(cx, "menu_full"));
    cx.on_action(|_: &SessionRefresh, cx| session(cx, "refresh"));
    cx.on_action(|_: &SessionMinimize, cx| session(cx, "minimize"));
    // The session in front (or the newest one still connecting).
    cx.on_action(|_: &SessionDisconnect, cx| session(cx, "disconnect"));

    set_menus(false, false, cx);
    // Until a window opens (started with --background): menu bar only, no Dock icon.
    if !main_window_open(cx) {
        cx.set_activation_policy(ActivationPolicy::Accessory);
    }

    // Dock icon and Remote menu follow the windows, session, and language.
    let mut last: Option<(bool, bool, bool, uulan_core::i18n::Lang)> = None;
    cx.observe(state, move |state, cx| {
        let s = state.read(cx);
        let in_session = !s.running.is_empty();
        // The ⌘ / ⌃ swap is for a session to a Windows host (which one is in front is the viewer's call).
        let swap_enabled = s.running.iter().any(|r| *r.ctl.host_os.lock().unwrap() != Some(uulan_core::proto::OS_MAC));
        let regular = in_session || main_window_open(cx);
        let lang = uulan_core::i18n::lang();
        if last != Some((regular, in_session, swap_enabled, lang)) {
            last = Some((regular, in_session, swap_enabled, lang));
            cx.set_activation_policy(if regular { ActivationPolicy::Regular } else { ActivationPolicy::Accessory });
            set_menus(in_session, swap_enabled, cx);
        }
    })
    .detach();
    let st = state.clone();
    cx.on_window_closed(move |cx, _| {
        // Closed to the menu bar: drop the Dock icon unless a session window is still up.
        if !main_window_open(cx) && st.read(cx).running.is_empty() {
            cx.set_activation_policy(ActivationPolicy::Accessory);
        }
    })
    .detach();
}

fn main_window_open(cx: &App) -> bool {
    cx.windows().iter().any(|w| w.downcast::<gpui_kit::base::Root>().is_some())
}

fn session(cx: &mut App, cmd: &str) {
    let f = cx.try_global::<crate::StateGlobal>().and_then(|g| g.0.read(cx).platform.session_command.clone());
    if let Some(f) = f {
        f(cmd);
    }
}

pub fn set_menus(in_session: bool, swap_enabled: bool, cx: &mut App) {
    let tr = uulan_core::i18n::tr;
    let off = !in_session;
    cx.set_menus([
        Menu::new("uulan").items([
            MenuItem::action(tr("打开主窗口", "Open Main Window"), OpenMain),
            MenuItem::separator(),
            MenuItem::action(tr("隐藏 uulan", "Hide uulan"), HideApp),
            MenuItem::action(tr("隐藏其他", "Hide Others"), HideOthers),
            MenuItem::action(tr("全部显示", "Show All"), ShowAll),
            MenuItem::separator(),
            MenuItem::action(tr("退出 uulan", "Quit uulan"), Quit),
        ]),
        Menu::new(tr("远程", "Remote")).items([
            MenuItem::action(tr("全屏", "Fullscreen"), SessionFullscreen).disabled(off),
            MenuItem::action(tr("游戏模式（锁定鼠标）", "Game Mode (lock cursor)"), SessionGame).disabled(off),
            MenuItem::action(tr("交换 ⌘ 与 Control", "Swap ⌘ and Control"), SessionSwap).disabled(!swap_enabled),
            MenuItem::action(tr("显示统计", "Show stats"), SessionStats).disabled(off),
            MenuItem::action(tr("全屏时显示悬浮按钮", "Show floating button in fullscreen"), SessionToolbar).disabled(off),
            MenuItem::separator(),
            MenuItem::action(tr("打开控制中心", "Open Control Center"), SessionMenu).disabled(off),
            MenuItem::action(tr("切换下一个屏幕", "Next Display"), SessionNextDisplay).disabled(off),
            MenuItem::action(tr("刷新画面", "Refresh Screen"), SessionRefresh).disabled(off),
            MenuItem::separator(),
            MenuItem::action(tr("最小化", "Minimize"), SessionMinimize).disabled(off),
            MenuItem::action(tr("断开连接", "Disconnect"), SessionDisconnect).disabled(off),
        ]),
        Menu::new(tr("窗口", "Window")).items([
            MenuItem::action(tr("最小化", "Minimize"), Minimize),
            MenuItem::action(tr("关闭窗口", "Close Window"), CloseWindow),
        ]),
    ]);
}

/// Starts uulan again once this process has exited: the bundle through Launch Services (a bare
/// binary run from Terminal is started directly).
pub fn spawn_relaunch() -> std::io::Result<()> {
    use std::process::{Command, Stdio};
    let exe = std::env::current_exe()?;
    // …/uulan.app/Contents/MacOS/uulan
    let bundle = exe.ancestors().nth(3).filter(|p| p.extension().is_some_and(|e| e == "app"));
    let start = if bundle.is_some() { "exec /usr/bin/open \"$1\"" } else { "exec \"$1\"" };
    Command::new("/bin/sh")
        .arg("-c")
        .arg(format!("while /bin/kill -0 \"$0\" 2>/dev/null; do sleep 0.2; done; {start}"))
        .arg(std::process::id().to_string())
        .arg(bundle.unwrap_or(&exe))
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn()
        .map(drop)
}
