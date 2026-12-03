package com.feedpulse.android.picker

/**
 * web の `sanitizeAutoTarget`（packages/shared/src/context.ts）の写し。
 * SDK とのずれを検出するため、上限値は SDK の定数を参照せず直接書く。
 * [violations] が空でなければ、サーバーは target を捨てるか値を欠落させる。
 */
object TargetSchema {
    private val platforms = setOf("web", "ios", "android", "flutter", "react-native")
    private val keys = setOf("platform", "screen", "id", "path", "rect", "label")
    private val scheme = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
    private val controls = Regex("[\\u0000-\\u001F\\u007F]")

    fun violations(m: Map<String, Any>): List<String> {
        val v = ArrayList<String>()
        for (k in m.keys) if (k !in keys) v += "unknown key $k"
        if (m["platform"] !in platforms) v += "platform"
        fun str(k: String): String? {
            val x = m[k] ?: return null
            if (x !is String) { v += "$k type"; return null }
            return x.replace(controls, "").trim()
        }
        fun limit(k: String, max: Int) {
            if ((str(k)?.length ?: 0) > max) v += "$k too long"
        }
        limit("id", 128)
        limit("path", 512)
        str("label") // 超過分はサーバーが先頭 200 文字に切る
        str("screen")?.let { s ->
            val name = scheme.find(s)?.groupValues?.get(1)?.lowercase()
            when {
                s.length > 2048 -> v += "screen too long"
                s.startsWith("/") || s.startsWith("http://", true) || s.startsWith("https://", true) -> Unit
                name != null && name != "http" && name != "https" -> v += "screen scheme"
                s.length > 512 -> v += "screen too long"
            }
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
