package com.feedpulse.android.picker

/**
 * 項目定義に基づくクライアント側の入力検証。サーバー（`validateFields`）と同じ規則・語彙（[FieldErrorCode]）で返す。
 * 最終的な判定はサーバーが行う。ここは往復を省くための事前チェック。
 *
 * 値の型: short_text / long_text / email / select / radio = String、number / rating = Number、
 * checkbox = Collection<String>。image / file は検証しない（値はそのまま送る）。
 * 定義に無いキーは無視する。
 */
object FormValidator {
    private const val DEFAULT_SHORT_MAX = 200
    private const val DEFAULT_LONG_MAX = 5000
    private const val EMAIL_MAX = 254
    private const val DEFAULT_RATING_MAX = 5.0

    /** JS の `\s` と `String.prototype.trim` が扱う空白（Kotlin の `\s` は ASCII のみなので明示する）。 */
    private const val WS = "\\t\\n\\u000B\\u000C\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"
    private val EMAIL = Regex("^[^$WS@]+@[^$WS@]+\\.[^$WS@]+$")

    fun validate(form: FeedpulseForm, fields: Map<String, Any?>): Map<String, FieldErrorCode> {
        val errors = LinkedHashMap<String, FieldErrorCode>()
        for (b in form.definition.blocks) {
            if (b.type == "image" || b.type == "file") continue
            val v = fields[b.id]
            if (isEmpty(v)) {
                if (b.required) errors[b.id] = FieldErrorCode.REQUIRED
                continue
            }
            check(b, v!!)?.let { errors[b.id] = it }
        }
        return errors
    }

    private fun isEmpty(v: Any?): Boolean = when (v) {
        null -> true
        is String -> v.isEmpty()
        is Collection<*> -> v.isEmpty()
        else -> false
    }

    /** 制御文字を除く。[keepWhitespace] なら TAB・LF・CR は残す（long_text）。 */
    private fun stripControl(s: String, keepWhitespace: Boolean): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            val code = c.code
            val control = code <= 0x1F || code == 0x7F
            val kept = keepWhitespace && (code == 0x09 || code == 0x0A || code == 0x0D)
            if (!control || kept) sb.append(c)
        }
        return sb.toString()
    }

    private fun isJsWhitespace(c: Char): Boolean = when (c.code) {
        0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x20, 0xA0, 0x1680, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000, 0xFEFF -> true
        else -> c.code in 0x2000..0x200A
    }

    private fun jsTrim(s: String): String {
        var start = 0
        var end = s.length
        while (start < end && isJsWhitespace(s[start])) start++
        while (end > start && isJsWhitespace(s[end - 1])) end--
        return s.substring(start, end)
    }

    private fun check(b: FeedpulseBlock, v: Any): FieldErrorCode? = when (b.type) {
        "short_text", "long_text" -> when {
            v !is String -> FieldErrorCode.TYPE
            else -> {
                val long = b.type == "long_text"
                val text = jsTrim(stripControl(v, keepWhitespace = long))
                val max = b.maxLength ?: if (long) DEFAULT_LONG_MAX else DEFAULT_SHORT_MAX
                when {
                    text.length > max -> FieldErrorCode.TOO_LONG
                    text.isEmpty() && b.required -> FieldErrorCode.REQUIRED
                    else -> null
                }
            }
        }
        "email" -> when {
            v !is String -> FieldErrorCode.TYPE
            else -> {
                val text = jsTrim(stripControl(v, keepWhitespace = false))
                if (text.length > EMAIL_MAX || !EMAIL.matches(text)) FieldErrorCode.INVALID_EMAIL else null
            }
        }
        "number" -> when {
            v !is Number || !v.toDouble().isFinite() -> FieldErrorCode.TYPE
            b.min != null && v.toDouble() < b.min -> FieldErrorCode.OUT_OF_RANGE
            b.max != null && v.toDouble() > b.max -> FieldErrorCode.OUT_OF_RANGE
            else -> null
        }
        "rating" -> when {
            v !is Number || !v.toDouble().isFinite() || v.toDouble() != Math.rint(v.toDouble()) -> FieldErrorCode.TYPE
            v.toDouble() < 1.0 || v.toDouble() > (b.max ?: DEFAULT_RATING_MAX) -> FieldErrorCode.OUT_OF_RANGE
            else -> null
        }
        "select", "radio" -> when {
            v !is String -> FieldErrorCode.TYPE
            b.options.none { it.value == v } -> FieldErrorCode.INVALID_OPTION
            else -> null
        }
        "checkbox" -> when {
            v !is Collection<*> || v.any { it !is String } -> FieldErrorCode.TYPE
            v.any { x -> b.options.none { it.value == x } } -> FieldErrorCode.INVALID_OPTION
            else -> null
        }
        else -> null
    }
}
