package com.feedpulse.android.picker

/**
 * web の `sanitizeAutoTarget`（`packages/shared/src/context.ts`）が target を丸ごと捨てる条件の写し。
 * 上限は SDK の定数（[TargetLimits]）を参照せず、web の値（`MAX_TARGET_*`）を直接書く。
 */
object TargetSchema {
    private val platforms = setOf("web", "ios", "android", "flutter", "react-native")
    private const val MAX_ID = 128
    private const val MAX_PATH = 512
    private const val MAX_SCREEN = 512
    private val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")

    fun violations(m: Map<String, Any>): List<String> {
        val v = ArrayList<String>()
        if (m["platform"] !is String || m["platform"] !in platforms) v += "platform"
        fun text(k: String): String? {
            val x = m[k] ?: return null
            if (x !is String) { v += "$k type"; return null }
            return x.filterNot { it.code <= 0x1F || it.code == 0x7F }.trim().ifEmpty { null }
        }
        fun limited(k: String, max: Int) {
            val t = text(k) ?: return
            if (t.length > max) v += "$k too long"
        }
        limited("id", MAX_ID)
        limited("path", MAX_PATH)
        text("screen")?.let { s ->
            val scheme = SCHEME.find(s)?.groupValues?.get(1)?.lowercase()
            val url = s.startsWith("/") || Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(s)
            if (!url && scheme != null && scheme != "http" && scheme != "https") v += "screen scheme"
            else if (!url && s.length > MAX_SCREEN) v += "screen too long"
        }
        if (m.containsKey("rect")) {
            val r = m["rect"] as? Map<*, *>
            if (r == null) v += "rect type" else for (k in listOf("x", "y", "w", "h")) {
                val n = r[k]
                if (n !is Number || !n.toDouble().isFinite()) v += "rect.$k"
            }
        }
        return v
    }
}
