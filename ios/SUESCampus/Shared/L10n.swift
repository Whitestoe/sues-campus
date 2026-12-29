import Foundation

/// 轻量本地化入口。
/// key 为简体中文源文案，英文翻译由 `Resources/Localizable.xcstrings` 提供；
/// 未匹配到翻译时回退到中文源文本。
enum L10n {
    /// 查找当前语言下的文案。
    static func text(_ key: String) -> String {
        NSLocalizedString(key, value: key, comment: "")
    }

    /// 按 `String(format:)` 规则填充 `%@`、`%lld` 等占位符。
    static func format(_ key: String, _ args: CVarArg...) -> String {
        String(format: text(key), locale: Locale.current, arguments: args)
    }
}
