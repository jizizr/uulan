//! Words for the person at the viewer (they sit at the other computer: `who` is "对方电脑" or
//! "对方 Mac", from `Host::who`).

pub fn bad_hello(who: &str) -> String {
    if uulan_core::i18n::is_en() {
        format!("{who} could not understand the connection request: uulan versions may not match. Please update both sides.")
    } else {
        format!("{who}没看懂这边发的连接请求：两边的 uulan 版本可能不一致，请都更新到最新版")
    }
}

pub fn version_mismatch(who: &str, viewer: u16) -> String {
    let v = uulan_core::proto::VERSION;
    if uulan_core::i18n::is_en() {
        format!("Incompatible uulan versions ({who} uses protocol v{v}, this device uses v{viewer}). Please update uulan on both devices.")
    } else {
        format!("两边的 uulan 版本不一致，连不上（{who}是协议 v{v}，这边是 v{viewer}）：请把两台设备上的 uulan 都更新到最新版")
    }
}

pub fn client_silent(who: &str, secs: u64) -> String {
    if uulan_core::i18n::is_en() {
        format!("{who} did not receive data for {secs}s and disconnected: the network dropped or UDP is blocked by a firewall.")
    } else {
        format!("{who} {secs} 秒没收到这边的数据，断开了连接：网络断了，或 UDP 被防火墙挡住了")
    }
}

pub fn replaced(who: &str) -> String {
    if uulan_core::i18n::is_en() {
        format!("Another device connected to {who}, replacing this session.")
    } else {
        format!("另一台设备同时连接了{who}，这次连接被顶替了")
    }
}

pub fn failed(who: &str, when: &str, e: &anyhow::Error) -> String {
    if uulan_core::i18n::is_en() {
        format!("{who} encountered an error {when} ({e:#}). Try reconnecting; if it persists, choose \"About › Export Logs\" on {who} and send the logs to the developer.")
    } else {
        format!("{who}{when}出错了（{e:#}）。再连一次试试；一直这样的话，在{who}上「关于 › 导出日志」，把日志发给开发者")
    }
}

pub fn host_off(who: &str) -> String {
    if uulan_core::i18n::is_en() {
        format!("uulan on {who} turned off \"Allow remote control\". Turn it on from the Host page on that computer.")
    } else {
        format!("{who}上的 uulan 关掉了「允许被控」：在那台电脑的「本机」页打开它")
    }
}

pub fn no_second_screen(who: &str) -> String {
    if uulan_core::i18n::is_en() {
        format!("{who} cannot add a second screen right now. Check the Second Screen page on that computer to see what is missing.")
    } else {
        format!("{who}现在加不了副屏：在那台电脑的「副屏」页可以看到缺什么")
    }
}
