// Lightweight i18n helper for the web viewer (shares preference codes with WASM:
// 0 = System, 1 = Zh, 2 = En).
const KEY = 'uulan.lang';

export function langPref() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY));
    if (v === 'zh' || v === 'en' || v === 'system') return v;
  } catch {
    // ignore storage errors
  }
  return 'system';
}

export function isEn() {
  const p = langPref();
  if (p === 'en') return true;
  if (p === 'zh') return false;
  const nav = (navigator.language || navigator.languages?.[0] || 'en').toLowerCase();
  return !nav.startsWith('zh');
}

export function langCode(p = langPref()) {
  if (p === 'zh') return 1;
  if (p === 'en') return 2;
  return 0;
}

export function setLangPref(p) {
  const next = p === 'zh' || p === 'en' ? p : 'system';
  try {
    localStorage.setItem(KEY, JSON.stringify(next));
  } catch {
    // ignore
  }
  applyDom();
  return next;
}

export function tr(zh, en) {
  return isEn() ? en : zh;
}

/** Updates <html lang>, <title>, and all elements with data-i18n* attributes. */
export function applyDom() {
  const en = isEn();
  document.documentElement.lang = en ? 'en' : 'zh-CN';
  document.title = en ? 'uulan Web Viewer' : 'uulan 网页控制';
  for (const el of document.querySelectorAll('[data-i18n]')) {
    el.textContent = tr(el.dataset.i18nZh ?? el.textContent, el.dataset.i18n);
  }
  for (const el of document.querySelectorAll('[data-i18n-placeholder]')) {
    el.placeholder = tr(el.dataset.i18nPlaceholderZh ?? el.placeholder, el.dataset.i18nPlaceholder);
  }
  for (const el of document.querySelectorAll('[data-i18n-aria]')) {
    el.setAttribute('aria-label', tr(el.dataset.i18nAriaZh ?? el.getAttribute('aria-label') ?? '', el.dataset.i18nAria));
  }
  for (const el of document.querySelectorAll('[data-i18n-title]')) {
    el.title = tr(el.dataset.i18nTitleZh ?? el.title, el.dataset.i18nTitle);
  }
}
