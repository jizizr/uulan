// What a phone or tablet has around the picture (UI_SPEC.md, 手机端): the toolbar at the right edge,
// or along the bottom of a phone held upright, and the panel it opens. The panel has what the menu
// has (`ui.items`, web-viewer/src/session.rs `by_name`), laid out for a thumb.

import { card, choice, go, heading, note, segments, slider, toggle } from './controls.js';
import { $, el, icon } from './dom.js';
import { tr } from './i18n.js';

export const touchModes = () => [
  { id: 'direct', title: tr('屏幕触控', 'Direct Touch'), note: tr('点哪里就是哪里：轻点左键，长按右键，按住拖动，双指滑动滚动', 'Tap to click, long-press to right-click, drag to move, two fingers to scroll') },
  { id: 'trackpad', title: tr('鼠标指针', 'Trackpad'), note: tr('屏幕当触控板：单指移动指针，轻点左键，双指轻点右键，长按后拖动，双指滑动滚动', 'Drag to move cursor, tap to click, two-finger tap to right-click, two-finger drag to scroll') },
];
export const hidingChoices = () => [['never', tr('始终显示', 'Always visible')], ['game', tr('游戏模式时隐藏', 'Hide in Game Mode')], ['always', tr('一直收起', 'Auto-hide')]];
export const speed = (s) => slider(tr('指针速度', 'Pointer speed'), { value: s.prefs.sensitivity, min: 0.25, max: 2.5, step: 0.05, say: (v) => `${v.toFixed(2)}×`, set: (v) => s.pref('sensitivity', v) });

const titles = () => ({
  display: tr('显示', 'Display'),
  screen: tr('超级屏', 'Super Screen'),
  codec: tr('编码', 'Codec'),
  resolution: tr('传输分辨率上限', 'Max resolution'),
  security: tr('安全', 'Security'),
  input: tr('鼠标与键盘', 'Mouse & Keyboard'),
  keys: tr('按键映射', 'Key mapping'),
  more: tr('更多', 'More'),
  files: tr('文件传输', 'File transfer'),
  network: tr('网络状态', 'Network'),
  hiding: tr('自动隐藏工具栏', 'Auto-hide toolbar'),
});
/** Why an entry can't be used, which the menu says at its end in brackets. */
const why = (e) => (e?.enabled === false ? /[（(]([^（）()]*)[）)]$/.exec(e.label)?.[1] : null);

export class Panel {
  /**
   * `s`: {ui(), settings(), stats(), host(), decoder(), qualities(): their names, prefs,
   * pref(key, value), pick(id), ask(v), arrange(), layout, whole(), fill(), watching(), watch(on),
   * paste(), release(), buzzes, full(): whether it is; fullscreen, turn: functions, where the
   * browser can}.
   */
  constructor(s) {
    this.s = s;
    this.box = $('panel');
    this.on = false;
    this.path = [];
    // It is dragged and scrolled, and none of it goes to the host.
    this.box.addEventListener('contextmenu', (e) => e.preventDefault());
  }

  open(...path) {
    this.on = true;
    this.path = path;
    this.box.hidden = false;
    this.draw();
    this.s.arrange();
  }

  shut() {
    if (!this.on) return;
    this.on = false;
    this.box.hidden = true;
    this.s.arrange();
  }

  /** A page up, or away. */
  back() {
    if (!this.path.length) return this.shut();
    this.path.pop();
    this.draw('back');
  }

  go(page) {
    this.path.push(page);
    this.draw('on');
  }

  /** `way`: how one got to the page; none: the same page, something in it has changed. */
  draw(way) {
    const ui = this.s.ui();
    // (Not under a finger that is on a slider.)
    if (!this.on || !ui || (!way && this.box.querySelector('input:active'))) return;
    const page = this.path.at(-1), old = this.box.querySelector('.page'), at = way ? 0 : old?.scrollTop ?? 0;
    const tiles = way ? 0 : this.box.querySelector('.tiles')?.scrollLeft ?? 0;
    const head = page
      ? el('header', {}, el('button', { 'aria-label': tr('返回', 'Back'), onclick: () => this.back() }, icon('back')), el('h2', {}, titles()[page]))
      : this.shield(ui);
    const body = el('div', { class: `page ${way ?? ''}` }, ...this[page ?? 'root'](ui, ui.items).flat().filter(Boolean));
    this.box.replaceChildren(head, body);
    body.scrollTop = at;
    const row = body.querySelector('.tiles');
    if (row) row.scrollLeft = tiles;
  }

  /** New statistics. */
  tick() {
    if (!this.on || this.path.at(-1) !== 'network') return;
    const shown = this.box.querySelectorAll('.fact b'), facts = this.facts();
    if (shown.length !== facts.length) return this.draw();
    facts.forEach(([, value], i) => (shown[i].textContent = value));
  }

  facts() {
    return [[tr('对方', 'Host'), this.s.host()], ...(this.s.stats()?.rows ?? []), [tr('解码', 'Decoder'), this.s.decoder()]];
  }

  // ---- pages ----

  /** Whether whoever is at the other computer can see what is done there. */
  shield(ui) {
    const [name, text, cls] = {
      cover: ['security', tr('隐私屏已开启，对方屏幕看不到操作', 'Privacy Screen is on; remote screen is hidden'), 'good'],
      dark: ['security', tr('对方屏幕已熄灭', 'Remote display is off'), 'good'],
      off: ['seen', tr('对方屏幕能看到你的操作', 'Remote screen is visible'), 'warn'],
    }[ui.privacy];
    return el('button', { class: `shield ${cls}`, onclick: () => this.go('security') }, icon(name), text, icon('forward'));
  }

  root(ui, items) {
    const { s } = this;
    const tile = (drawn, label, run, { on, cls = '' } = {}) =>
      el('button', { class: `tile ${cls}`, ...(on !== undefined && { 'aria-pressed': !!on }), onclick: run }, icon(drawn), label);
    const away = (run) => () => {
      this.shut();
      run();
    };
    const modes = touchModes();
    const mode = modes.find((m) => m.id === s.prefs.mode);
    return [
      el('div', { class: 'tiles' }, ...[
        tile('disconnect', tr('退出远控', 'Disconnect'), away(() => s.pick(items.Disconnect.id)), { cls: 'bad' }),
        s.fullscreen && tile(s.full() ? 'exit_fullscreen' : 'fullscreen', s.full() ? tr('退出全屏', 'Exit fullscreen') : tr('全屏', 'Fullscreen'), away(s.fullscreen)),
        s.turn && tile('rotate', tr('旋转屏幕', 'Rotate'), away(s.turn)),
        tile(items.Audio.checked ? 'audio' : 'audio_off', tr('声音', 'Audio'), () => s.pick(items.Audio.id), { on: items.Audio.checked }),
        tile('eye', tr('仅观看', 'View only'), () => {
          s.watch(!s.watching());
          this.draw();
        }, { on: s.watching() }),
        s.layout.zoomed ? tile('whole', tr('完整显示', 'Fit'), s.whole) : tile('fill', tr('铺满屏幕', 'Fill'), s.fill),
        tile('paste', tr('粘贴', 'Paste'), away(s.paste)),
        tile('refresh', tr('刷新画面', 'Refresh'), () => s.pick(items.Refresh.id)),
      ].filter(Boolean)),
      heading(tr('操作', 'Controls')),
      card(toggle(tr('游戏模式', 'Game Mode'), ui.game, away(() => s.pick(items.Game.id)), { note: tr('指针锁在对方画面里，适合转视角的游戏', 'Locks pointer inside the remote view for games') })),
      card(
        el('div', { class: 'pad' }, segments(modes, s.prefs.mode, (v) => {
          s.pref('mode', v);
          this.draw();
        }), note(mode.note)),
        s.prefs.mode === 'trackpad' && toggle(tr('显示鼠标按键', 'Show mouse buttons'), s.prefs.buttons, (on) => s.pref('buttons', on)),
      ),
      card(...['display', 'security', 'input', 'more'].map((p) => go(titles()[p], () => this.go(p)))),
    ];
  }

  display(ui, items) {
    const { s } = this, own = items.Quality.at(-1), custom = own.checked, set = s.settings();
    const picked = (list) => list.find((e) => e.checked)?.id;
    const at = items.Quality.findIndex((e) => e.checked);
    const parts = [
      heading(tr('帧率与画质', 'Frame rate & Quality')),
      card(
        el('div', { class: 'pad' },
          segments(items.Fps.toReversed().map((e) => ({ id: e.id, title: e.label.replace(' ', '') })), picked(items.Fps), s.pick, { label: tr('帧率', 'Frame rate') }),
          segments([{ id: false, title: tr('预设画质', 'Preset') }, { id: true, title: tr('自定义码率', 'Custom') }], custom, (on) => (on ? s.ask({ do: 'mbps', mbps: set.custom_mbps }) : s.pick(items.Quality[2].id))),
          !custom && segments(items.Quality.slice(0, -1).map((e, i) => ({ id: e.id, title: s.qualities()[i], detail: `${ui.mbps[i]}M` })), picked(items.Quality), s.pick, { label: tr('画质', 'Quality') })),
        custom && slider(tr('码率上限', 'Bitrate limit'), { value: set.custom_mbps, min: 2, max: 400, step: 2, say: (v) => `${v} Mbit/s`, set: (v) => s.ask({ do: 'mbps', mbps: v }) }),
        el('div', { class: 'pad' }, note(tr(`画面一直在动时最多约 ${Math.round((ui.mbps[at] * 60) / 8)} MB/分钟，不动时少得多`, `Up to ~${Math.round((ui.mbps[at] * 60) / 8)} MB/min with continuous motion; much less when idle`)))),
    ];
    if (ui.displays.length || items.SuperScreen) {
      parts.push(heading(tr('多显示屏管理', 'Displays')), card(
        ...ui.displays.map((d) => choice(d.label, d.current, () => s.pick(d.id), { detail: d.tip })),
        items.SuperScreen && go(titles().screen, () => this.go('screen'), { value: items.SuperScreen.some((e) => e.checked) ? tr('已开启', 'On') : tr('关闭', 'Off') })));
    }
    const chosen = (list) => list.find((e) => e.checked)?.label.replace(/[（(].*/, '').trim();
    const flag = (e, title, small) => toggle(title, e.checked, () => s.pick(e.id), { note: why(e) ?? small, off: e.enabled === false });
    parts.push(heading(tr('画面', 'Video')), card(
      go(titles().resolution, () => this.go('resolution'), { value: chosen(items.Resolution) }),
      go(titles().codec, () => this.go('codec'), { value: chosen(items.Codec) }),
      flag(items.Chroma444, tr('4:4:4 清晰文字', '4:4:4 Clear Text'), tr('小字和彩色文字更清楚，码率更高', 'Sharper small and colored text; higher bitrate')),
      flag(items.Regions, tr('局部更新', 'Region updates'), tr('只传屏幕上变化的部分', 'Stream only changed regions')),
      flag(items.CursorInVideo, tr('光标画进视频', 'Render cursor in video'))),
    note(tr('画面按这块屏幕的大小传，放大后自动换成更清楚的一档，不用手动调分辨率。', 'Video scales to your screen automatically and sharpens when zoomed in.')));
    return parts;
  }

  screen(ui, items) {
    return [
      note(tr('对方的窗口集中到一块选定大小的虚拟显示器上，实体显示器不出画面。再点一次恢复。', 'Moves remote windows onto a virtual display and blanks physical screens. Click again to restore.')),
      // (The one that is on is picked again to end it.)
      card(...items.SuperScreen.map((e) => choice(e.label, false, () => this.s.pick(e.id))).map((b, i) => {
        b.setAttribute('aria-checked', items.SuperScreen[i].checked);
        return b;
      })),
    ];
  }

  choices(list) {
    return card(...list.map((e) => choice(e.label, e.checked, () => this.s.pick(e.id), { off: e.enabled === false })));
  }

  codec(ui, items) {
    return [this.choices(items.Codec)];
  }

  resolution(ui, items) {
    return [this.choices(items.Resolution), note(tr('一般不用限制。对方显卡编码太慢、帧率上不去时再选低一档。', 'Usually no limit is needed. Lower only if the remote encoder struggles.'))];
  }

  security(ui, items) {
    const { s } = this, { Privacy: cover, DisplayOff: dark, PickPrivacyImage: image, ClearPrivacyImage: black } = items;
    if (!cover && !dark) return [note(tr('对方的系统不支持隐私屏。', 'Privacy Screen is not supported on the remote OS.'))];
    return [
      card(
        cover && toggle(tr('隐私屏', 'Privacy Screen'), cover.checked, () => s.pick(cover.id), { note: tr('对方屏幕盖黑，这边照常看到桌面', 'Covers the remote screen while you continue viewing') }),
        dark && toggle(tr('熄屏', 'Display Off'), dark.checked, () => s.pick(dark.id), { note: tr('对方的显示器不出画面，断开后自动恢复', 'Turns off remote physical displays; restores on disconnect') })),
      image && card(
        go(tr('隐私屏图片', 'Privacy screen image'), () => s.pick(image.id), { value: black.enabled ? tr('更换', 'Change') : tr('选择图片', 'Choose'), once: true }),
        black.enabled && go(tr('恢复黑屏', 'Reset to black'), () => s.pick(black.id), { once: true, tint: 'warn' })),
    ];
  }

  input(ui, items) {
    const { s } = this;
    return [
      heading(tr('鼠标', 'Mouse')),
      card(speed(s), toggle(tr('自然滚动', 'Natural scrolling'), s.prefs.natural, (on) => s.pref('natural', on), { note: tr('双指滑动时，画面跟着手指走', 'Content follows fingers when scrolling') }),
        s.buzzes && toggle(tr('震动反馈', 'Haptics'), s.prefs.buzz, (on) => s.pref('buzz', on))),
      heading(tr('键盘', 'Keyboard')),
      card(items.MapKey && go(titles().keys, () => this.go('keys'), { note: tr('接了实体键盘时用', 'For physical keyboards') }), go(tr('释放所有按键', 'Release all keys'), s.release, { once: true })),
    ];
  }

  keys(ui) {
    // The menu has a submenu per key, called what it is now.
    const subs = ui.menus.devices.filter((e) => e.items && /→/.test(e.label));
    return [
      ...subs.flatMap((e) => [heading(e.label), this.choices(e.items)]),
      card(go(tr('还原默认按键', 'Reset keys to default'), () => this.s.pick(ui.items.ResetKeys.id), { once: true, off: !ui.items.ResetKeys.enabled })),
    ];
  }

  more(ui, items) {
    const { s } = this;
    return [
      card(
        go(titles().files, () => this.go('files')),
        go(titles().network, () => this.go('network'), { value: s.stats()?.rows.find(([k]) => k === '网络' || k === 'Network')?.[1] }),
        go(titles().hiding, () => this.go('hiding'), { value: hidingChoices().find(([id]) => id === s.prefs.hide)[1] })),
      card(toggle(tr('剪贴板同步', 'Clipboard sync'), items.Clipboard.checked, () => s.pick(items.Clipboard.id)), go(tr('粘贴本机文字', 'Paste local text'), () => {
        this.shut();
        s.paste();
      }, { once: true })),
      card(toggle(tr('保持屏幕常亮', 'Keep screen awake'), s.prefs.awake, (on) => s.pref('awake', on))),
    ];
  }

  files(ui, items) {
    const { s } = this;
    const row = (e, title, tint) => e && e.enabled !== false && go(title, () => {
      this.shut();
      s.pick(e.id);
    }, { once: true, tint });
    return [
      card(row(items.SendFiles, tr('发送文件…', 'Send files…')), row(items.BrowseFiles, tr('从对方下载…', 'Download from remote…')), row(items.PullFiles, tr('接收对方复制的文件', 'Receive copied files'))),
      items.CancelFiles.enabled && card(row(items.CancelFiles, tr('取消所有传输', 'Cancel all transfers'), 'bad')),
    ];
  }

  network(ui, items) {
    const fact = (name, value) => el('div', { class: 'fact' }, name, el('b', {}, value));
    return [card(...this.facts().map((r) => fact(...r))), card(toggle(tr('在画面旁显示统计', 'Show stats beside video'), items.Stats.checked, () => this.s.pick(items.Stats.id)))];
  }

  hiding() {
    const { s } = this;
    return [
      card(...hidingChoices().map(([id, title]) => choice(title, s.prefs.hide === id, () => {
        s.pref('hide', id);
        this.draw();
      }))),
      note(tr('收起后屏幕边上留一个小标签，点它工具栏就回来，几秒不用再自己收起。', 'Leaves a small edge tab when hidden; tap it to show the toolbar briefly.')),
    ];
  }
}

const SWIPE = 48;

/** The four things done most, always at hand. A swipe along it goes to the next display. */
export class Rail {
  /** `s`: {panel(), keyboard(), desktop(), windows(), display(step), hides(), arrange(), buzz()}. */
  constructor(s) {
    this.s = s;
    this.box = $('rail');
    this.tab = $('rail-tab');
    this.out = false;
    let from = null, swiped = false;
    const button = (name, drawn, label, run) => {
      const b = el('button', { 'data-do': name, onclick: () => {
        if (swiped) return;
        s.buzz();
        this.used();
        run();
      } }, icon(drawn), el('span', {}, label));
      return b;
    };
    this.dots = el('div', { class: 'dots' });
    this.box.append(
      button('panel', 'center', tr('操作', 'Controls'), s.panel), button('keyboard', 'devices', tr('键盘', 'Keys'), s.keyboard),
      button('desktop', 'desktop', tr('显示桌面', 'Desktop'), s.desktop), button('windows', 'windows', tr('展示所有窗口', 'Windows'), s.windows), this.dots);
    const along = (e) => (this.box.offsetWidth > this.box.offsetHeight ? e.clientX : e.clientY);
    this.box.addEventListener('pointerdown', (e) => ([from, swiped] = [along(e), false]));
    this.box.addEventListener('pointermove', (e) => {
      if (from === null || swiped || Math.abs(along(e) - from) < SWIPE || !this.dots.children.length) return;
      swiped = true;
      this.used();
      s.display(along(e) < from ? 1 : -1);
    });
    for (const t of ['pointerup', 'pointercancel']) this.box.addEventListener(t, () => (from = null));
    this.tab.append(icon('up'));
    this.tab.onclick = () => {
      s.buzz();
      this.used();
    };
  }

  /** One that hides itself stays for a while after each use. */
  used() {
    clearTimeout(this.timer);
    this.out = true;
    this.timer = setTimeout(() => {
      this.out = false;
      this.s.arrange();
    }, 5000);
    this.s.arrange();
  }

  /** Updates button labels when the language changes. */
  relabel() {
    const labels = {
      panel: tr('操作', 'Controls'),
      keyboard: tr('键盘', 'Keys'),
      desktop: tr('显示桌面', 'Desktop'),
      windows: tr('展示所有窗口', 'Windows'),
    };
    for (const b of this.box.querySelectorAll('button[data-do]')) {
      const span = b.querySelector('span');
      if (span && labels[b.dataset.do]) span.textContent = labels[b.dataset.do];
    }
  }

  draw(ui, watching) {
    this.dots.replaceChildren(...(ui?.displays ?? []).map((d) => el('i', { class: d.current ? 'on' : '' })));
    for (const b of this.box.querySelectorAll('button')) b.disabled = !ui || (watching && b.dataset.do !== 'panel');
  }

  /** `on`: there is one at all; `open`: its panel is. Whether it is out. */
  place(on, open) {
    const out = on && (!this.s.hides() || this.out || open);
    this.box.hidden = !on;
    this.box.classList.toggle('away', !out);
    this.box.inert = !out;
    this.box.querySelector('[data-do=panel]').setAttribute('aria-expanded', open);
    this.tab.hidden = !on || out;
    return out;
  }
}
