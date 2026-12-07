package com.feedpulse.android.picker

/**
 * 項目定義に基づくクライアント側の入力検証。規則はサーバー（web の `validateFields`）と同じで、[FieldErrorCode] の語彙で返す。
 * 最終的な判定はサーバーが行う。ここは往復を省くための事前チェック。
 *
 * 値の型: short_text / long_text / email / select / radio = String、number / rating = Number、
 * checkbox = Collection<String>、image / file = アップロード ID（小文字 UUID）の Collection<String>。文字列は制御文字の除去と前後の空白の除去をした後の値で判定する。
 * 項目定義に無いキーは無視する。
 * image / file はアップロード ID の形式・重複・個数だけを見る（ファイルの中身・サイズ・種別の判定はサーバー）。
 */
object FormValidator {
    private const val DEFAULT_SHORT_MAX = 200
    private const val DEFAULT_LONG_MAX = 5000
    private const val DEFAULT_RATING_MAX = 5.0
    private const val EMAIL_MAX = 254
    private val UUID = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    /** JS の `\s` / `String.prototype.trim` が対象にする文字。 */
    private const val JS_SPACE = "\\u0009-\\u000D\\u0020\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"
    private val EMAIL = Regex("^[^$JS_SPACE@]+@[^$JS_SPACE@]+\\.[^$JS_SPACE@]+$")
    private val TRIM = Regex("^[$JS_SPACE]+|(?<![$JS_SPACE])[$JS_SPACE]+$")
    private val CONTROL = Regex("[\\u0000-\\u001F\\u007F]")
    private val CONTROL_KEEP_NEWLINES = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

    fun validate(form: FeedpulseForm, fields: Map<String, Any?>): Map<String, FieldErrorCode> {
        val errors = LinkedHashMap<String, FieldErrorCode>()
        for (b in form.definition.blocks) {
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

    private fun clean(s: String, keepNewlines: Boolean = false): String =
        s.replace(if (keepNewlines) CONTROL_KEEP_NEWLINES else CONTROL, "").replace(TRIM, "")

    private fun check(b: FeedpulseBlock, v: Any): FieldErrorCode? = when (b.type) {
        "short_text", "long_text" -> if (v !is String) {
            FieldErrorCode.TYPE
        } else {
            val isLong = b.type == "long_text"
            val text = clean(v, keepNewlines = isLong)
            when {
                text.length > (b.maxLength ?: if (isLong) DEFAULT_LONG_MAX else DEFAULT_SHORT_MAX) -> FieldErrorCode.TOO_LONG
                text.isEmpty() && b.required -> FieldErrorCode.REQUIRED
                else -> null
            }
        }
        "email" -> if (v !is String) {
            FieldErrorCode.TYPE
        } else {
            val text = clean(v)
            if (text.length > EMAIL_MAX || !EMAIL.matches(text)) FieldErrorCode.INVALID_EMAIL else null
        }
        "number" -> when {
            v !is Number || !v.toDouble().isFinite() -> FieldErrorCode.TYPE
            b.min != null && v.toDouble() < b.min -> FieldErrorCode.OUT_OF_RANGE
            b.max != null && v.toDouble() > b.max -> FieldErrorCode.OUT_OF_RANGE
            else -> null
        }
        "rating" -> when {
            v !is Number || !v.toDouble().isFinite() || v.toDouble() % 1.0 != 0.0 -> FieldErrorCode.TYPE
            v.toDouble() < 1 || v.toDouble() > (b.max ?: DEFAULT_RATING_MAX) -> FieldErrorCode.OUT_OF_RANGE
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
        "image", "file" -> when {
            v !is Collection<*> -> FieldErrorCode.TYPE
            v.any { it !is String || !UUID.matches(it) } || v.toSet().size != v.size -> FieldErrorCode.INVALID_UPLOAD
            b.maxFiles != null && v.size > b.maxFiles -> FieldErrorCode.TOO_MANY_FILES
            else -> null
        }
        else -> null
    }
}
