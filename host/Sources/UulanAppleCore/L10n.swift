import Foundation

/// Lightweight, zero-dependency localization shared across macOS and iOS Swift code.
/// Preference codes match Rust's `uulan_core::i18n::Language`:
///   0 = System, 1 = Zh (Simplified Chinese), 2 = En (English).
public enum UulanL10n {
    private static let lock = NSLock()
    private static var prefCode: UInt8 = 0

    public static func setPreference(_ code: UInt8) {
        lock.lock()
        prefCode = code
        lock.unlock()
    }

    public static func preferenceCode() -> UInt8 {
        lock.lock()
        let code = prefCode
        lock.unlock()
        return code
    }

    /// True when the effective language is English.
    public static var isEn: Bool {
        let code = preferenceCode()
        switch code {
        case 1: return false
        case 2: return true
        default:
            if let first = Locale.preferredLanguages.first?.lowercased() {
                return !first.hasPrefix("zh")
            }
            return false
        }
    }

    /// Picks Simplified Chinese or English according to the current language preference.
    public static func tr(_ zh: String, _ en: String) -> String {
        isEn ? en : zh
    }
}
