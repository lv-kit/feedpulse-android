package com.feedpulse.android.picker

import android.content.Context
import android.os.Build

/** `context.app` に載せるアプリのバージョン情報。空・未指定の項目は送らない。 */
internal object AppInfo {
    private const val MAX_LENGTH = 128

    /**
     * 自動取得した値（PackageInfo の versionName / versionCode）に、指定された値を優先して重ねる。
     * 全項目が空なら空の Map（`app` 自体を送らない）。
     */
    fun build(
        detected: () -> Pair<String?, String?>,
        version: String?,
        build: String?,
        environment: String?,
        sdk: String? = null,
    ): Map<String, String> {
        val (autoVersion, autoBuild) = detected()
        val out = LinkedHashMap<String, String>()
        clean(version ?: autoVersion)?.let { out["version"] = it }
        clean(build ?: autoBuild)?.let { out["build"] = it }
        clean(environment)?.let { out["environment"] = it }
        clean(sdk)?.let { out["sdk"] = it }
        return out
    }

    private fun clean(v: String?): String? = v?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_LENGTH)

    /** versionName と versionCode。読めなければ null。 */
    fun fromPackage(context: Context): Pair<String?, String?> {
        val app = context.applicationContext
        return try {
            @Suppress("DEPRECATION")
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            info.versionName to code.toString()
        } catch (_: Exception) {
            null to null
        }
    }
}
