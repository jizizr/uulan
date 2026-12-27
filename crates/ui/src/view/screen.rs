//! 副屏: one picture and one thing to do. Which computer is the main one and which the screen is
//! drawn, and drawn the same way in all three states: another device becomes a screen of this
//! computer (started on that device), this computer becomes a screen of another one (started
//! here), or one is in use, which then is all there is on the page.

use super::*;
use uulan_core::second_screen::{self as words, Shown, Side, TextSize};

const DESK: (f32, f32) = (176., 110.);
const SLOT: (f32, f32) = (138., 86.);
const GAP: f32 = 6.;

/// The main computer in a picture: the one with the keyboard.
fn main_box(name: String, theme: &Theme) -> impl IntoElement {
    v_flex()
        .w(px(DESK.0))
        .h(px(DESK.1))
        .p_2()
        .gap_1p5()
        .items_center()
        .justify_center()
        .rounded(px(8.))
        .border_1()
        .border_color(theme.muted_foreground.opacity(0.5))
        .bg(theme.muted)
        .child(div().max_w_full().truncate().font_weight(FontWeight::MEDIUM).child(name))
        .child(Icon::new(IconName::Keyboard).text_color(theme.muted_foreground))
}

/// The screen beside it.
fn screen_box(name: String, theme: &Theme) -> Div {
    v_flex()
        .w(px(SLOT.0))
        .h(px(SLOT.1))
        .p_2()
        .items_center()
        .justify_center()
        .rounded(px(8.))
        .border_1()
        .border_color(theme.primary)
        .bg(theme.primary.opacity(0.14))
        .text_center()
        .child(div().max_w_full().truncate().font_weight(FontWeight::MEDIUM).child(name))
}

/// The main computer's pointer going over to the screen.
fn drawing(main: String, screen: String, theme: &Theme) -> impl IntoElement {
    h_flex()
        .py_6()
        .gap(px(GAP))
        .justify_center()
        .child(main_box(main, theme))
        .child(
            div().relative().child(screen_box(screen, theme)).child(
                div()
                    .absolute()
                    .left(px(-GAP / 2. - 8.))
                    .top(px(SLOT.1 - 26.))
                    .child(Icon::new(IconName::MousePointer).text_color(theme.foreground)),
            ),
        )
}

/// What is in use, with the way out.
fn in_use_row(c: Hsla, text: String, end: Button) -> impl IntoElement {
    h_flex().px_4().py_3().gap_6().justify_between().child(status_item(c, text)).child(end)
}

impl MainView {
    pub(super) fn screen_page(&mut self, cx: &mut Context<Self>) -> AnyElement {
        let tr = uulan_core::i18n::tr;
        let theme = cx.theme().clone();
        let page = v_flex().gap_5().child(page_header(
            tr("副屏", "Second Screen"),
            tr("多一块屏幕，窗口可以拖过去", "Extend your desktop onto another device"),
            None,
            &theme,
        ));
        let in_use: Vec<AnyElement> = [self.my_second_screen(cx), self.being_second_screen(cx)].into_iter().flatten().collect();
        if !in_use.is_empty() {
            return page.children(in_use).into_any_element();
        }
        let s = self.state.read(cx);
        let hosts = s.host_supported();
        // A password that was refused is asked for again where it was typed.
        let be = self.be_screen || !hosts || s.screen_wrong_password.is_some();
        let which = hosts.then(|| {
            h_flex().child(segmented(
                "screen-which",
                vec![
                    tr("给这台电脑加一块屏", "Add a screen to this computer").into(),
                    tr("让这台电脑当副屏", "Use this computer as a screen").into(),
                ],
                Some(be as usize),
                false,
                &theme,
                cx.listener(|this, ix: &usize, _, cx| this.pick_screen_use(*ix == 1, cx)),
            ))
        });
        let content = if be { self.be_a_screen(cx) } else { self.add_a_screen(cx) };
        page.child(v_flex().gap_3().children(which).child(content)).into_any_element()
    }

    /// 让这台电脑当副屏 or, not `be`, 给这台电脑加一块屏.
    pub fn pick_screen_use(&mut self, be: bool, cx: &mut Context<Self>) {
        self.be_screen = be;
        self.screen_pw_for = None;
        self.state.update(cx, |s, _| s.screen_wrong_password = None);
        cx.notify();
    }

    /// This computer has a second screen now: where it is, and the places it could be.
    fn my_second_screen(&self, cx: &mut Context<Self>) -> Option<AnyElement> {
        let theme = cx.theme().clone();
        let s = self.state.read(cx);
        let shown = s.second_screen()?.clone();
        let me = s.platform.device_name.clone();
        let name = words::device_name(&shown.name);
        let title = match shown.side {
            Some(side) => format!("{name} · {}", side.label()),
            None => name.clone(),
        };
        let end = Button::new("second-screen-end")
            .danger()
            .small()
            .label(uulan_core::i18n::tr("结束", "End"))
            .on_click(cx.listener(|this, _, _, cx| this.state.update(cx, |s, _| s.host_disconnect())));
        Some(
            group(&theme)
                .child(in_use_row(theme.success, title, end))
                .child(match shown.side {
                    Some(_) => self.desk(&shown, name, me, cx).into_any_element(),
                    None => h_flex().py_6().justify_center().child(screen_box(name, &theme)).into_any_element(),
                })
                .into_any_element(),
        )
    }

    /// The main display with the second screen beside it. The other sides are empty places: a click
    /// moves it there.
    fn desk(&self, shown: &Shown, name: String, me: String, cx: &mut Context<Self>) -> impl IntoElement {
        let theme = cx.theme().clone();
        let slot = |side: Side, cx: &mut Context<Self>| {
            if shown.side == Some(side) {
                return screen_box(name.clone(), &theme).into_any_element();
            }
            div()
                .id(("second-screen-side", side.code() as usize))
                .w(px(SLOT.0))
                .h(px(SLOT.1))
                .flex()
                .items_center()
                .justify_center()
                .rounded(px(8.))
                .border_1()
                .border_dashed()
                .border_color(theme.muted_foreground.opacity(0.4))
                .text_sm()
                .text_color(theme.muted_foreground.opacity(0.))
                .cursor_pointer()
                .hover(|d| d.border_color(theme.primary).bg(theme.primary.opacity(0.06)).text_color(theme.foreground))
                .child(if uulan_core::i18n::is_en() {
                    format!("Place {}", side.label())
                } else {
                    format!("放到{}", side.label())
                })
                .on_click(cx.listener(move |this, _, _, cx| this.state.update(cx, |s, _| s.move_second_screen(side))))
                .into_any_element()
        };
        v_flex()
            .py_6()
            .gap(px(GAP))
            .items_center()
            .child(slot(Side::Above, cx))
            .child(
                h_flex()
                    .gap(px(GAP))
                    .items_center()
                    .child(slot(Side::Left, cx))
                    .child(main_box(me, &theme))
                    .child(slot(Side::Right, cx)),
            )
            .child(slot(Side::Below, cx))
    }

    /// This computer is a screen of another now (its session window is in front, usually).
    fn being_second_screen(&self, cx: &mut Context<Self>) -> Option<AnyElement> {
        let theme = cx.theme().clone();
        let s = self.state.read(cx);
        let me = s.platform.device_name.clone();
        let rows: Vec<(String, u16, bool, String)> =
            s.running.iter().filter(|r| r.second_screen).map(|r| (r.addr.clone(), r.port, r.connected(), r.name.clone())).collect();
        if rows.is_empty() {
            return None;
        }
        let groups = rows.into_iter().enumerate().map(|(i, (addr, port, connected, name))| {
            let en = uulan_core::i18n::is_en();
            let tr = uulan_core::i18n::tr;
            let (dot, text) = if connected {
                (
                    theme.success,
                    if en { format!("Second screen for {name}") } else { format!("{name} 的副屏") },
                )
            } else {
                (
                    theme.ring,
                    if en { format!("Connecting to {name}…") } else { format!("正在连接 {name}…") },
                )
            };
            let end = Button::new(("screen-stop", i))
                .danger()
                .small()
                .label(if connected { tr("结束", "End") } else { tr("取消", "Cancel") })
                .on_click(cx.listener(move |this, _, _, cx| this.state.update(cx, |s, _| s.stop_session(&addr, port))));
            group(&theme).child(in_use_row(dot, text, end)).child(drawing(name, me.clone(), &theme))
        });
        Some(v_flex().gap_3().children(groups).into_any_element())
    }

    /// 让这台电脑当副屏: the computers it can be a screen of.
    fn be_a_screen(&mut self, cx: &mut Context<Self>) -> AnyElement {
        let tr = uulan_core::i18n::tr;
        let theme = cx.theme().clone();
        let s = self.state.read(cx);
        let hosts = s.screen_hosts();
        let me = s.platform.device_name.clone();
        let text_size = s.cfg.settings.second_screen_text;
        let message = s.message.as_ref().map(|m| (m.error, m.text.clone()));
        // Its password was refused: asked for again.
        let asking = self.screen_pw_for.clone().or_else(|| s.screen_wrong_password.clone());
        let mut list = v_flex().p_1().gap_px();
        if hosts.is_empty() {
            list = list.child(
                div()
                    .px_3()
                    .py_3()
                    .text_sm()
                    .text_center()
                    .text_color(theme.muted_foreground)
                    .child(tr("没找到别的电脑。在那台电脑上打开 uulan，允许被控", "No other computers found. Open uulan there and allow remote control")),
            );
        }
        for (i, h) in hosts.into_iter().enumerate() {
            let target = (h.addr.clone(), h.port);
            let busy = s.session_for(&h.addr, h.port).is_some();
            let ask = !busy && asking.as_ref() == Some(&target);
            // Only what stands in the way is worth a line.
            let sub = match () {
                _ if busy => tr("正在远程控制它，断开后才能当副屏", "Currently controlling this computer; disconnect first").into(),
                _ if h.too_old => tr("那台电脑上的 uulan 要先更新", "Update uulan on that computer first").into(),
                _ if h.cannot => tr("那台电脑还没装虚拟显示器", "Virtual display is not installed on that computer").into(),
                _ if !h.online => tr("离线", "Offline").into(),
                _ => target_string(&h.addr, h.port),
            };
            let can = !busy && !h.too_old && !h.cannot;
            let (password, start) = (h.password.clone(), target.clone());
            let row = h_flex()
                .gap_3()
                .px_3()
                .py_2()
                .child(dot(if h.online { theme.success } else { theme.muted_foreground.opacity(0.5) }))
                .child(card_text(h.name.clone(), sub, os_name(h.os), h.online && can, &theme))
                .when(can && !ask, |d| {
                    d.child(
                        Button::new(("be-screen", i))
                            .map(|b| if h.online { b.primary() } else { b.outline() })
                            .small()
                            .label(tr("开始", "Start"))
                            .on_click(cx.listener(move |this, _, window, cx| {
                                if password.is_empty() {
                                    this.ask_screen_password(start.clone(), window, cx);
                                } else {
                                    let (a, p) = start.clone();
                                    this.start_second_screen(&a, p, &password, cx);
                                }
                            })),
                    )
                });
            list = list.child(row);
            if ask {
                list = list.child(
                    h_flex()
                        .pl(px(34.))
                        .pr_3()
                        .pb_2()
                        .gap_2()
                        .child(Input::new(&self.screen_pw).mask_toggle().w(px(230.)))
                        .child(
                            Button::new(("be-screen-pw", i))
                                .primary()
                                .small()
                                .label(tr("开始", "Start"))
                                .on_click(cx.listener(|this, _, _, cx| this.start_with_password(cx))),
                        )
                        .child(Button::new(("be-screen-cancel", i)).ghost().small().label(tr("取消", "Cancel")).on_click(cx.listener(
                            |this, _, _, cx| {
                                this.screen_pw_for = None;
                                this.state.update(cx, |s, _| s.screen_wrong_password = None);
                                cx.notify();
                            },
                        ))),
                );
            }
        }
        let sizes = segmented(
            "screen-text",
            TextSize::ALL.map(|t| t.label().into()).to_vec(),
            TextSize::ALL.iter().position(|t| *t == text_size),
            false,
            &theme,
            cx.listener(|this, ix: &usize, _, cx| {
                if let Some(t) = TextSize::ALL.get(*ix).copied() {
                    this.state.update(cx, |s, cx| {
                        s.cfg.settings.second_screen_text = t;
                        s.save();
                        cx.notify();
                    });
                }
            }),
        );
        group(&theme)
            .child(drawing(tr("另一台电脑", "Another computer").into(), me, &theme))
            .child(div().border_t_1().border_color(theme.border).child(list))
            .children(message.map(|(err, t)| {
                div()
                    .px_4()
                    .py_3()
                    .border_t_1()
                    .border_color(theme.border)
                    .text_sm()
                    .text_color(if err { theme.danger } else { theme.muted_foreground })
                    .child(t)
            }))
            .child(setting_row(tr("文字大小", "Text size"), None, sizes, false, &theme))
            .into_any_element()
    }

    /// 给这台电脑加一块屏: started on the other device, so here is only what to press there. What
    /// stands in the way takes that line's place, with the button that puts it right.
    fn add_a_screen(&mut self, cx: &mut Context<Self>) -> AnyElement {
        let tr = uulan_core::i18n::tr;
        let theme = cx.theme().clone();
        let s = self.state.read(cx);
        let me = s.platform.device_name.clone();
        let password = s.cfg.host.password.clone();
        let show = self.show_host_password;
        let next = if !s.host_on {
            let allow = Button::new("screen-host-on")
                .primary()
                .small()
                .label(tr("允许", "Allow"))
                .on_click(cx.listener(|this, _, _, cx| this.state.update(cx, |s, cx| s.set_host_enabled(true, cx))));
            setting_row(tr("先允许别的设备连接这台电脑", "Allow other devices to connect to this computer first"), None, allow, false, &theme).into_any_element()
        } else if s.permission_needed() {
            let open = Button::new("screen-perm").primary().small().label(tr("去打开", "Open")).on_click(cx.listener(|this, _, _, cx| {
                this.state.update(cx, |s, cx| {
                    s.page = Page::Host;
                    cx.notify();
                })
            }));
            setting_row(tr("还差系统权限", "System permissions required"), None, open, false, &theme).into_any_element()
        } else if let Some((why, fix)) = s.second_screen_missing() {
            let install: AnyElement = match fix {
                Some(index) => Button::new("screen-fix")
                    .primary()
                    .small()
                    .label(tr("安装", "Install"))
                    .on_click(cx.listener(move |this, _, _, cx| {
                        if let Some(h) = this.state.read(cx).platform.host.clone() {
                            h.open_permission_settings(index);
                        }
                    }))
                    .into_any_element(),
                None => div().into_any_element(),
            };
            setting_row(tr("还差虚拟显示器", "Virtual display required"), Some(why.into()), install, false, &theme).into_any_element()
        } else {
            let bold = |t: String| div().font_weight(FontWeight::SEMIBOLD).child(t);
            let how = h_flex()
                .flex_wrap()
                .justify_center()
                .gap_1()
                .child(tr("在那台设备上打开 uulan，点", "Open uulan on that device and tap"))
                .child(bold(me.clone()))
                .child("→")
                .child(bold(words::screen_label().into()));
            let eye = Button::new("screen-pw-show")
                .icon(if show { IconName::EyeOff } else { IconName::Eye })
                .ghost()
                .xsmall()
                .tooltip(if show { tr("隐藏", "Hide") } else { tr("显示", "Show") })
                .on_click(cx.listener(|this, _, _, cx| {
                    this.show_host_password = !this.show_host_password;
                    cx.notify();
                }));
            let password = h_flex()
                .gap_1()
                .text_color(theme.muted_foreground)
                .child(tr("密码", "Password"))
                .child(
                    div()
                        .font_family(theme.mono_font_family.clone())
                        .text_color(theme.foreground)
                        .child(if show { password } else { "••••••".into() }),
                )
                .child(eye);
            v_flex()
                .py_4()
                .gap_2()
                .items_center()
                .border_t_1()
                .border_color(theme.border)
                .child(how)
                .child(password)
                .into_any_element()
        };
        group(&theme).child(drawing(me, tr("手机、平板或电脑", "Phone, tablet, or computer").into(), &theme)).child(next).into_any_element()
    }

    fn ask_screen_password(&mut self, target: (String, u16), window: &mut Window, cx: &mut Context<Self>) {
        self.screen_pw.update(cx, |i, cx| i.set_value("", window, cx));
        let focus = self.screen_pw.read(cx).focus_handle(cx);
        window.focus(&focus, cx);
        self.screen_pw_for = Some(target);
        cx.notify();
    }

    pub(super) fn start_with_password(&mut self, cx: &mut Context<Self>) {
        let Some((addr, port)) = self.screen_pw_for.clone().or_else(|| self.state.read(cx).screen_wrong_password.clone()) else { return };
        let pw = self.screen_pw.read(cx).value().to_string();
        if pw.is_empty() {
            return self.state.update(cx, |s, cx| {
                s.set_message(
                    true,
                    uulan_core::i18n::tr("请输入密码，在主电脑的「副屏」页可以看到", "Enter the password shown on the main computer's Second Screen page"),
                );
                cx.notify();
            });
        }
        self.start_second_screen(&addr, port, &pw, cx);
    }

    fn start_second_screen(&mut self, addr: &str, port: u16, password: &str, cx: &mut Context<Self>) {
        self.screen_pw_for = None;
        self.state.update(cx, |s, cx| {
            s.start_second_screen(addr, port, password, cx);
            cx.notify();
        });
    }
}
