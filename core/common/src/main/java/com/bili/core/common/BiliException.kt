package com.bili.core.common

/** 统一异常模型：接口错误、风控、网络错误全部显式抛出，禁止静默降级。 */
sealed class BiliException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Api(val code: Int, val messageText: String) : BiliException("B站接口错误 $code: $messageText") {
        val isRisk: Boolean
            get() = code == -412 || code == 412 || code == -352 || code == -509 || code == 799
    }

    class Http(val status: Int, val bodySnippet: String) : BiliException("HTTP $status: ${bodySnippet.take(160)}") {
        val isRisk: Boolean get() = status == 412 || status == 403
    }

    class Network(message: String, cause: Throwable? = null) : BiliException(message, cause)
    class Parse(message: String, cause: Throwable? = null) : BiliException(message, cause)
    class AuthRequired(message: String = "请先登录") : BiliException(message)
}

val Throwable.isRiskError: Boolean
    get() = when (this) {
        is BiliException.Api -> isRisk
        is BiliException.Http -> isRisk
        else -> false
    }
