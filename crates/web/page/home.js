// The page before a session: the computers one can connect to, and the settings.

import { card, go, heading, line, note, segments, select, slider, toggle } from './controls.js';
import { $, el, icon, toast } from './dom.js';
import { langCode, langPref, setLangPref, tr } from './i18n.js';
import { hidingChoices, speed, touchModes } from './panel.js';

const OS = ['Mac', 'Windows'];

export const store = {
  get(key, or) {
    try {
      return JSON.parse(localStorage.getItem(`uulan.${key}`)) ?? or;
    } catch {
      return or;
    }
  },
  set(key, v) {
    try {
      localStorage.setItem(`uulan.${key}`, JSON.stringify(v));
    } catch {
      // Private windows may not keep anything: it holds for this visit.
    }
  },
};

/** 外观: 'system', 'light' or 'dark'. */
export function theme(v = store.get('theme', 'system')) {
  store.set('theme', v);
  document.documentElement.dataset.theme = v;
}

/** The modifiers: in Settings.key_map, on a PC (and as its values), on a Mac. */
const KEYS = [['ctrl', 'Ctrl', '⌃ Control'], ['alt', 'Alt', '⌥ Option'], ['win', 'Win', '⌘ Command']];
const USUAL = { ctrl: 'Win', alt: 'Alt', win: 'Ctrl' };

export class Home {
  /** `s`: {connect(device, password, keep), settings, saveSettings(), prefs, pref(key, value), coarse, mac, buzzes, pickPrivacy(), clearPrivacy()}. */
  constructor(s) {
    this.s = s;
    this.saved = store.get('devices', []);
    this.found = [];
    this.info = null;
    $('rescan').prepend(icon('refresh'));
    $('rescan').onclick = () => this.scan();
    for (const b of $('nav').querySelectorAll('button')) {
      b.prepend(icon(b.dataset.page === 'devices' ? 'display' : 'center'));
      b.onclick = () => this.page(b.dataset.page);
    }
    $('manual').onsubmit = (e) => {
      e.preventDefault();
      const m = /^\[?([^\]\s]+?)\]?(?::(\d{1,5}))?$/.exec($('address').value.trim());
      if (m) this.open({ host: m[1], port: Number(m[2] ?? 47800), name: m[1] });
    };
    $('password-no').onclick = () => $('password').close('no');
    const field = $('password-text'), eye = $('password-eye');
    // (An iPhone's keyboard doesn't submit a dialog's form by itself.)
    field.onkeydown = (e) => {
      if (e.key !== 'Enter' || e.isComposing) return;
      e.preventDefault();
      $('password').close('yes');
    };
    eye.append(icon('eye'));
    eye.onclick = () => {
      const seen = field.type === 'password';
      field.type = seen ? 'text' : 'password';
      eye.setAttribute('aria-pressed', seen);
      field.focus();
    };
  }

  page(name) {
    for (const b of $('nav').querySelectorAll('button')) b.setAttribute('aria-current', b.dataset.page === name ? 'page' : 'false');
    for (const p of ['devices', 'settings']) $(`page-${p}`).hidden = p !== name;
    $('home').scrollTop = $(`page-${name}`).scrollTop = 0;
  }

  async start() {
    this.info = await fetch('api/info', { cache: 'no-store' }).then((r) => r.json());
    $('via').textContent = tr(`由 ${this.info.name} 提供`, `Served by ${this.info.name}`);
    $('by-address').hidden = !this.info.others;
    this.draw();
    if (this.info.others) this.scan();
    else $('rescan').hidden = true;
  }

  async scan() {
    const b = $('rescan');
    b.disabled = true;
    b.lastChild.textContent = tr('正在搜索', 'Scanning');
    const known = this.saved.filter((d) => !d.here && d.host).map((d) => `${d.host}:${d.port}`).join(',');
    try {
      this.found = await fetch(`api/devices?saved=${encodeURI(known)}`, { cache: 'no-store' }).then((r) => r.json());
    } catch {
      // The gateway is away: what is known stays listed.
    }
    b.disabled = false;
    b.lastChild.textContent = tr('刷新', 'Refresh');
    this.draw();
  }

  same(a, b) {
    return a.id && b.id ? a.id === b.id : !!a.here === !!b.here && a.host === b.host && a.port === b.port;
  }

  list() {
    const { info } = this;
    const here = { here: true, id: info.id, name: info.name, os: info.os, port: info.port, online: true };
    const all = [here];
    for (const f of this.found) if (!f.here && !all.some((d) => this.same(d, f))) all.push({ ...f, online: true });
    if (info.others) for (const d of this.saved) if (!all.some((x) => this.same(x, d)) && !d.here) all.push({ ...d, online: false });
    return all.map((d) => ({ ...this.saved.find((x) => this.same(x, d)), ...d }));
  }

  draw() {
    if (!this.info) return;
    const device = (d) => {
      const where = d.here ? tr('提供这个网页的电脑', 'Host serving this page') : d.port === 47800 ? d.host : `${d.host}:${d.port}`;
      const main = d.displays?.find((x) => x.main) ?? d.displays?.[0];
      const size = main && `${main.width}×${main.height}${d.displays.length > 1 ? tr(` 等 ${d.displays.length} 块屏`, ` +${d.displays.length - 1}`) : ''}`;
      const known = this.saved.some((x) => this.same(x, d));
      return el('div', { class: d.online ? 'device on' : 'device' },
        el('button', { class: 'open', onclick: () => this.open(d) },
          el('span', { class: 'screen' }, icon('display')),
          el('span', { class: 'who' }, el('strong', {}, d.name),
            el('small', {}, [OS[d.os], where, size].filter(Boolean).join(' · ')),
            el('small', { class: 'state' }, el('i'), [d.online ? tr('在线', 'Online') : tr('没有搜到', 'Not found'), d.password != null && tr('已记住密码', 'Password saved')].filter(Boolean).join(' · '))),
          el('span', { class: 'do' }, d.password != null ? tr('一键连接', 'Quick connect') : tr('连接', 'Connect'))),
        known ? el('button', { class: 'forget', title: tr('忘掉这台电脑和它的密码', 'Forget this computer and password'), 'aria-label': tr(`忘掉 ${d.name}`, `Forget ${d.name}`), onclick: () => this.forget(d) }, icon('close')) : null);
    };
    const all = this.list(), away = all.filter((d) => !d.online);
    $('devices').replaceChildren(...[
      el('div', { class: 'devices' }, ...all.filter((d) => d.online).map(device)),
      this.info.others && all.filter((d) => d.online).length < 2 && note($('rescan').disabled ? tr('正在搜索局域网里的其他电脑…', 'Searching for other computers on the local network…') : tr('没有搜到其他电脑。请确认对方打开了 uulan 并允许被控，两台电脑在同一局域网。', 'No other computers found. Ensure uulan is open with remote control enabled on the same local network.')),
      away.length > 0 && heading(tr('最近连接', 'Recent')),
      away.length > 0 && el('div', { class: 'devices' }, ...away.map(device)),
    ].filter(Boolean));
  }

  forget(d) {
    const before = this.saved;
    this.saved = this.saved.filter((x) => !this.same(x, d));
    store.set('devices', this.saved);
    this.draw();
    toast(tr(`已忘掉 ${d.name}`, `Forgot ${d.name}`), { label: tr('撤销', 'Undo'), run: () => {
      this.saved = before;
      store.set('devices', this.saved);
      this.draw();
    } }, 6000);
  }

  /** What is worth keeping of a device one was connected to. */
  remember(d) {
    const { here, id, name, os, host, port, display, native, password } = d;
    this.saved = [{ here, id, name, os, host, port, display, native, password }, ...this.saved.filter((x) => !this.same(x, d))].slice(0, 24);
    store.set('devices', this.saved);
    this.draw();
  }

  open(d) {
    if (d.password != null) return this.s.connect(d, d.password, true);
    this.ask(d);
  }

  /** `why`: what was wrong with the last one. */
  ask(d, why) {
    const box = $('password'), field = $('password-text');
    $('password-title').textContent = tr(`连接 ${d.name}`, `Connect to ${d.name}`);
    $('password-why').textContent = why ?? tr('输入那台电脑「本机」页上的密码', 'Enter the password shown on the Host tab of that computer');
    $('password-why').className = why ? 'bad' : 'dim';
    field.value = '';
    field.type = 'password';
    $('password-eye').setAttribute('aria-pressed', false);
    box.returnValue = '';
    // Not at once: Safari colours what is around the page by what it sees at the edges, and would
    // keep the grey this dialog puts there.
    box.onclose = () => box.returnValue === 'yes' && setTimeout(() => this.s.connect(d, field.value, $('password-keep').checked), 60);
    box.showModal();
    field.focus();
  }

  trouble(text) {
    $('trouble').textContent = text ?? '';
    $('trouble').hidden = !text;
    if (text) this.page('devices');
  }

  // ---- settings ----

  /** `can`: the engine's; `stream`: the choices (session_ui::stream_options_json); `about`: lines. */
  drawSettings(can, stream, about) {
    const { s } = this, v = s.settings, again = () => this.drawSettings(can, stream, about);
    const set = (key, value) => {
      v[key] = value;
      s.saveSettings();
    };
    const flag = (key, title, small, off) => toggle(title, v[key] && !off, (on) => set(key, on), { note: small, off });
    const list = (key, title, rows, small) => select(title, rows, v[key], (id) => set(key, id), { note: small });
    const parts = [
      heading(tr('外观', 'Appearance')),
      card(el('div', { class: 'pad' }, segments([
        { id: 'system', title: tr('跟随系统', 'System') },
        { id: 'light', title: tr('浅色', 'Light') },
        { id: 'dark', title: tr('深色', 'Dark') },
      ], store.get('theme', 'system'), theme, { label: tr('外观', 'Appearance') }))),
      heading(tr('语言 / Language', 'Language')),
      card(el('div', { class: 'pad' }, segments([
        { id: 'system', title: tr('跟随系统', 'System') },
        { id: 'zh', title: '简体中文' },
        { id: 'en', title: 'English' },
      ], langPref(), (p) => {
        setLangPref(p);
        if (this.info) $('via').textContent = tr(`由 ${this.info.name} 提供`, `Served by ${this.info.name}`);
        $('rescan').lastChild.textContent = tr('刷新', 'Refresh');
        this.draw();
        this.s.setLang?.(langCode(p));
        again();
      }, { label: tr('语言', 'Language') }))),
      heading(tr('画面', 'Video'), tr('会话中也能改，改了马上保存', 'Can also be changed during a session; saves immediately')),
      card(
        el('div', { class: 'pad' },
          segments(stream.fps_choices.map((f) => ({ id: f, title: tr(`${f}帧`, `${f} fps`) })), v.fps, (f) => set('fps', f), { label: tr('帧率', 'Frame rate') }),
          segments(stream.qualities.map((q) => ({ id: q.id, title: q.label })), v.quality, (q) => {
            set('quality', q);
            again();
          }, { label: tr('画质', 'Quality') })),
        v.quality === 'Custom' && slider(tr('码率上限', 'Bitrate limit'), { value: v.custom_mbps, min: 2, max: 400, step: 2, say: (n) => `${n} Mbit/s`, set: (n) => set('custom_mbps', n) }),
        list('max_resolution', tr('传输分辨率上限', 'Max stream resolution'), stream.resolutions.map((r) => [r.id, r.label]), tr('对方显卡跟不上时再降低', 'Lower if the host encoder struggles')),
        list('codec', tr('编码', 'Codec'), stream.codecs.map((c) => [c.id, c.label, c.id === 'Hevc' && !can.hevc]), can.hevc ? null : tr('这个浏览器不能解码 HEVC，用 H.264', 'This browser cannot decode HEVC; using H.264')),
        flag('regions', tr('局部更新', 'Region updates'), can.regions ? tr('控制 Mac 时只传屏幕上变化的部分', 'Stream only changed screen regions from Mac hosts') : tr('这个浏览器用不了（需要 WebGPU 或 WebGL 2）', 'Unavailable in this browser (requires WebGPU or WebGL 2)'), !can.regions),
        flag('chroma_444', tr('4:4:4 清晰文字', '4:4:4 Clear Text'), can.regions_444 || can.hevc_444 ? tr('小字和彩色文字更清楚，占用更多带宽', 'Sharper small and colored text; uses more bandwidth') : tr('这个浏览器拿不到完整的色彩', 'Full chroma is unavailable in this browser'), !can.regions_444 && !can.hevc_444),
        flag('cursor_in_video', tr('光标画进视频', 'Render cursor in video'), tr('默认用本地光标，鼠标手感不受画面延迟影响', 'Uses a local cursor by default for zero input lag'))),
      heading(tr('声音与剪贴板', 'Audio & Clipboard')),
      card(flag('audio', tr('声音', 'Audio'), tr('播放对方电脑的声音', 'Play audio from the remote computer')), flag('clipboard', tr('剪贴板同步', 'Clipboard sync'), tr('两边复制的文字和图片互通', 'Share copied text and images between both sides'))),
    ];
    if (s.coarse) {
      const modes = touchModes();
      const mode = modes.find((m) => m.id === s.prefs.mode);
      parts.push(heading(tr('触摸', 'Touch')), card(
        el('div', { class: 'pad' }, segments(modes, s.prefs.mode, (m) => {
          s.pref('mode', m);
          again();
        }), note(mode.note)),
        s.prefs.mode === 'trackpad' && toggle(tr('显示鼠标按键', 'Show mouse buttons'), s.prefs.buttons, (on) => s.pref('buttons', on)),
        speed(s),
        toggle(tr('自然滚动', 'Natural scrolling'), s.prefs.natural, (on) => s.pref('natural', on), { note: tr('双指滑动时，画面跟着手指走', 'Content follows fingers when scrolling with two fingers') }),
        s.buzzes && toggle(tr('震动反馈', 'Haptics'), s.prefs.buzz, (on) => s.pref('buzz', on)),
        select(tr('自动隐藏工具栏', 'Auto-hide toolbar'), hidingChoices(), s.prefs.hide, (id) => s.pref('hide', id)),
        toggle(tr('保持屏幕常亮', 'Keep screen awake'), s.prefs.awake, (on) => s.pref('awake', on))));
    } else {
      parts.push(...this.keyMap(v, again));
    }
    const has = !!store.get('privacy');
    parts.push(
      heading(tr('会话', 'Session')),
      card(
        flag('show_stats', tr('显示统计', 'Show stats'), s.coarse ? tr('帧率、码率和延迟，放在画面旁边的黑边里', 'FPS, bitrate, and latency shown in the margin') : tr('窗口模式在标题栏，全屏时在右下角', 'Shown in the title bar or bottom-right in fullscreen')),
        !s.coarse && flag('show_toolbar', tr('全屏时显示悬浮按钮', 'Show floating button in fullscreen'), tr('不用时缩进屏幕边缘一半，可以拖到任意一边', 'Tucks into any screen edge when idle')),
        line(tr('隐私屏图片', 'Privacy screen image'), has ? tr('开启隐私屏时，对方屏幕显示你选的图片', 'Shown on the remote screen when Privacy Screen is enabled') : tr('开启隐私屏时，对方屏幕显示黑屏', 'Remote screen shows black when Privacy Screen is enabled'),
          has ? el('button', { onclick: () => s.clearPrivacy() }, tr('恢复黑屏', 'Reset to black')) : null, el('button', { onclick: () => s.pickPrivacy() }, has ? tr('更换…', 'Change…') : tr('选择…', 'Choose…')))),
      heading(tr('关于', 'About')),
      card(...about.map(([name, value, why]) => line(name, why, el('span', { class: 'value' }, value)))));
    $('settings').replaceChildren(...parts);
  }

  /** 按键映射: one to one, so the key that was the new one gets what this one had. */
  keyMap(v, again) {
    const { mac } = this.s, now = v.key_map ?? (v.swap_ctrl_cmd ? USUAL : { ctrl: 'Ctrl', alt: 'Alt', win: 'Win' });
    const own = (k) => k[mac ? 2 : 1], theirs = (k) => k[mac ? 1 : 2];
    const usual = (m) => KEYS.every(([key]) => m[key] === USUAL[key]);
    const set = (m) => {
      v.key_map = m;
      // For versions that only know the switch it was.
      v.swap_ctrl_cmd = usual(m);
      this.s.saveSettings();
      again();
    };
    return [
      heading(tr('按键映射', 'Key mapping'), mac ? tr('控制 Windows 时，这台 Mac 的修饰键对应对方的哪个键', 'Maps modifier keys on this Mac when controlling Windows') : tr('控制 Mac 时，这台电脑的修饰键对应对方的哪个键', 'Maps modifier keys on this computer when controlling a Mac')),
      card(
        ...KEYS.map((k) => select(own(k), KEYS.map((to) => [to[1], theirs(to)]), now[k[0]], (to) => {
          const other = KEYS.find(([key]) => now[key] === to)[0];
          set({ ...now, [other]: now[k[0]], [k[0]]: to });
        })),
        go(tr('还原默认按键', 'Reset keys to default'), () => set({ ...USUAL }), { once: true, off: usual(now) })),
    ];
  }
}
