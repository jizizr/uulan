//! Lightweight internationalization (Simplified Chinese and English) with zero extra dependencies.

use serde::{Deserialize, Serialize};
use std::cell::Cell;
use std::sync::atomic::{AtomicU8, Ordering};

/// Resolved runtime language.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Lang {
    Zh,
    En,
}

/// User-selectable language preference stored in `config.json`.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub enum Language {
    #[default]
    System,
    Zh,
    En,
}

static CURRENT_LANGUAGE: AtomicU8 = AtomicU8::new(0);
static SYSTEM_LANG: AtomicU8 = AtomicU8::new(0);

thread_local! {
    static THREAD_LANG: Cell<Option<Lang>> = const { Cell::new(None) };
}

impl Language {
    pub const ALL: [Language; 3] = [Language::System, Language::Zh, Language::En];

    pub fn set_current(self) {
        CURRENT_LANGUAGE.store(self.code(), Ordering::Relaxed);
    }

    pub fn current() -> Language {
        Language::from_code(CURRENT_LANGUAGE.load(Ordering::Relaxed))
    }

    pub fn code(self) -> u8 {
        match self {
            Language::System => 0,
            Language::Zh => 1,
            Language::En => 2,
        }
    }

    pub fn from_code(code: u8) -> Language {
        match code {
            1 => Language::Zh,
            2 => Language::En,
            _ => Language::System,
        }
    }

    pub fn id(self) -> &'static str {
        match self {
            Language::System => "System",
            Language::Zh => "Zh",
            Language::En => "En",
        }
    }

    /// Display label. Concrete languages use autonyms so users can always switch back.
    pub fn label(self) -> &'static str {
        match self {
            Language::System => tr("跟随系统", "System"),
            Language::Zh => "简体中文",
            Language::En => "English",
        }
    }
}

/// Overrides the detected system language (used by mobile hosts and the browser viewer).
pub fn set_system_lang(lang: Lang) {
    SYSTEM_LANG.store(if lang == Lang::Zh { 1 } else { 2 }, Ordering::Relaxed);
}

/// Sets the active user language preference.
pub fn set_language(lang: Language) {
    lang.set_current();
}

/// Sets the active user language preference from its numeric code (0 = System, 1 = Zh, 2 = En).
pub fn set_language_code(code: u8) {
    Language::from_code(code).set_current();
}

/// Temporarily forces `lang` on the current thread (for race-free parallel tests).
pub fn with_lang<R>(lang: Lang, f: impl FnOnce() -> R) -> R {
    struct Guard(Option<Lang>);
    impl Drop for Guard {
        fn drop(&mut self) {
            THREAD_LANG.with(|c| c.set(self.0));
        }
    }
    let prev = THREAD_LANG.with(|c| {
        let p = c.get();
        c.set(Some(lang));
        p
    });
    let _guard = Guard(prev);
    f()
}

fn parse_lang_tag(s: &str) -> Option<Lang> {
    let lower = s.trim().to_ascii_lowercase();
    if lower.is_empty() || lower == "c" || lower == "posix" {
        return None;
    }
    if lower.starts_with("zh") {
        Some(Lang::Zh)
    } else if lower.starts_with("en") {
        Some(Lang::En)
    } else {
        None
    }
}

#[cfg(unix)]
fn env_locale_lang() -> Option<Lang> {
    for var in ["LC_ALL", "LC_MESSAGES", "LANG"] {
        if let Ok(val) = std::env::var(var) {
            let trimmed = val.trim();
            if trimmed.is_empty() || trimmed.eq_ignore_ascii_case("c") || trimmed.eq_ignore_ascii_case("posix") {
                continue;
            }
            return Some(if trimmed.to_ascii_lowercase().starts_with("zh") {
                Lang::Zh
            } else {
                Lang::En
            });
        }
    }
    None
}

#[cfg(target_os = "macos")]
fn macos_preferred_lang() -> Option<Lang> {
    use std::ffi::c_void;
    const UTF8: u32 = 0x0800_0100;
    #[link(name = "CoreFoundation", kind = "framework")]
    extern "C" {
        fn CFLocaleCopyPreferredLanguages() -> *const c_void;
        fn CFArrayGetCount(array: *const c_void) -> isize;
        fn CFArrayGetValueAtIndex(array: *const c_void, idx: isize) -> *const c_void;
        fn CFStringGetCString(string: *const c_void, buffer: *mut u8, buffer_size: isize, encoding: u32) -> bool;
        fn CFRelease(cf: *const c_void);
    }
    unsafe {
        let arr = CFLocaleCopyPreferredLanguages();
        if arr.is_null() {
            return None;
        }
        let result = if CFArrayGetCount(arr) > 0 {
            let first = CFArrayGetValueAtIndex(arr, 0);
            let mut buf = [0u8; 64];
            if !first.is_null() && CFStringGetCString(first, buf.as_mut_ptr(), buf.len() as isize, UTF8) {
                let len = buf.iter().position(|&b| b == 0).unwrap_or(buf.len());
                let s = std::str::from_utf8(&buf[..len]).unwrap_or("");
                Some(if s.to_ascii_lowercase().starts_with("zh") {
                    Lang::Zh
                } else {
                    Lang::En
                })
            } else {
                None
            }
        } else {
            None
        };
        CFRelease(arr);
        result
    }
}

/// Detects the system UI language, honoring `UULAN_LANG` first when set.
pub fn detect_system_lang() -> Lang {
    #[cfg(not(target_arch = "wasm32"))]
    if let Ok(val) = std::env::var("UULAN_LANG") {
        if let Some(l) = parse_lang_tag(&val) {
            return l;
        }
    }

    #[cfg(windows)]
    {
        let id = unsafe { windows::Win32::Globalization::GetUserDefaultUILanguage() };
        if (id & 0x3ff) == 0x04 {
            return Lang::Zh;
        }
        return Lang::En;
    }

    #[cfg(target_os = "macos")]
    {
        if let Some(l) = env_locale_lang() {
            return l;
        }
        if let Some(l) = macos_preferred_lang() {
            return l;
        }
        return Lang::En;
    }

    #[cfg(all(unix, not(target_os = "macos")))]
    {
        return env_locale_lang().unwrap_or(Lang::En);
    }

    #[cfg(target_arch = "wasm32")]
    {
        Lang::En
    }
}

fn system_lang() -> Lang {
    #[cfg(not(target_arch = "wasm32"))]
    if let Ok(val) = std::env::var("UULAN_LANG") {
        if let Some(l) = parse_lang_tag(&val) {
            return l;
        }
    }
    match SYSTEM_LANG.load(Ordering::Relaxed) {
        1 => Lang::Zh,
        2 => Lang::En,
        _ => {
            let detected = detect_system_lang();
            SYSTEM_LANG.store(if detected == Lang::Zh { 1 } else { 2 }, Ordering::Relaxed);
            detected
        }
    }
}

/// Returns the active resolved language.
pub fn lang() -> Lang {
    if let Some(l) = THREAD_LANG.with(Cell::get) {
        return l;
    }
    match Language::current() {
        Language::Zh => Lang::Zh,
        Language::En => Lang::En,
        Language::System => system_lang(),
    }
}

/// Returns `true` when English is the active language.
#[inline]
pub fn is_en() -> bool {
    lang() == Lang::En
}

/// Selects between Simplified Chinese (`zh`) and English (`en`) static strings.
#[inline]
pub fn tr(zh: &'static str, en: &'static str) -> &'static str {
    if is_en() {
        en
    } else {
        zh
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn with_lang_overrides_and_restores() {
        with_lang(Lang::En, || {
            assert!(is_en());
            assert_eq!(tr("中文", "English"), "English");
            with_lang(Lang::Zh, || {
                assert!(!is_en());
                assert_eq!(tr("中文", "English"), "中文");
            });
            assert!(is_en());
        });
    }

    #[test]
    fn language_codes_and_ids_round_trip() {
        for l in Language::ALL {
            assert_eq!(Language::from_code(l.code()), l);
            let parsed: Language = serde_json::from_value(serde_json::Value::String(l.id().into())).unwrap();
            assert_eq!(parsed, l);
        }
        assert_eq!(Language::Zh.label(), "简体中文");
        assert_eq!(Language::En.label(), "English");
    }

    #[test]
    fn parse_tags() {
        assert_eq!(parse_lang_tag("zh-CN"), Some(Lang::Zh));
        assert_eq!(parse_lang_tag("zh_Hans"), Some(Lang::Zh));
        assert_eq!(parse_lang_tag("en-US"), Some(Lang::En));
        assert_eq!(parse_lang_tag("en"), Some(Lang::En));
        assert_eq!(parse_lang_tag("C"), None);
        assert_eq!(parse_lang_tag("POSIX"), None);
        assert_eq!(parse_lang_tag(""), None);
    }
}
