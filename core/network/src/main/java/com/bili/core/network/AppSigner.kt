package com.bili.core.network

import java.security.MessageDigest
import java.util.Locale

/** App 接口 appkey/sign 签名（android_hd），与 blbl 保持一致。 */
object AppSigner {
    const val APP_KEY_ANDROID_HD = "dfca71928277209b"
    const val APP_SEC_ANDROID_HD = "b5475a8825547a4fc26c7d518eaaa02e"

    fun signQuery(
        params: Map<String, String>,
        appKey: String = APP_KEY_ANDROID_HD,
        appSec: String = APP_SEC_ANDROID_HD,
        nowEpochSec: Long = System.currentTimeMillis() / 1000,
    ): Map<String, String> {
        val out = params.toMutableMap()
        out["appkey"] = appKey
        out["ts"] = nowEpochSec.toString()
        val query =
            out.entries.sortedBy { it.key }
                .joinToString("&") { (k, v) -> "${WbiSigner.encodePublic(k)}=${WbiSigner.encodePublic(v)}" }
        out["sign"] = md5Hex(query + appSec)
        return out
    }

    private fun md5Hex(s: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }
}
