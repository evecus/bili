package com.bili.feature.login

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.bili.core.common.BiliException
import com.bili.core.data.BiliRepository
import com.bili.core.model.QrCodeInfo
import com.bili.core.model.QrLoginState
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: BiliRepository,
) : ViewModel() {
    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _state = MutableStateFlow(QrLoginState.WAITING)
    val state: StateFlow<QrLoginState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** 短信验证码发送状态。 */
    private val _smsSending = MutableStateFlow(false)
    val smsSending: StateFlow<Boolean> = _smsSending.asStateFlow()

    /** 短信登录提交中。 */
    private val _smsLoggingIn = MutableStateFlow(false)
    val smsLoggingIn: StateFlow<Boolean> = _smsLoggingIn.asStateFlow()

    /** 验证码发送成功后的倒计时秒数，0 表示可再次发送。 */
    private val _smsCountdown = MutableStateFlow(0)
    val smsCountdown: StateFlow<Int> = _smsCountdown.asStateFlow()

    private val _smsError = MutableStateFlow<String?>(null)
    val smsError: StateFlow<String?> = _smsError.asStateFlow()

    private var pollJob: Job? = null
    private var smsCaptchaKey: String? = null

    init {
        refreshQr()
    }

    fun refreshQr() {
        pollJob?.cancel()
        _error.value = null
        _state.value = QrLoginState.WAITING
        viewModelScope.launch {
            runCatching { repository.qrGenerate() }
                .onSuccess { info ->
                    _qrBitmap.value = encodeQr(info)
                    startPolling(info)
                }
                .onFailure { _error.value = describe(it) }
        }
    }

    private fun startPolling(info: QrCodeInfo) {
        pollJob?.cancel()
        pollJob =
            viewModelScope.launch {
                while (isActive) {
                    delay(2000L)
                    val result = runCatching { repository.qrPoll(info.authCode) }
                    if (result.isFailure) {
                        _error.value = describe(result.exceptionOrNull())
                        continue
                    }
                    when (val value = result.getOrThrow()) {
                        QrLoginState.CONFIRMED, QrLoginState.ERROR -> {
                            _state.value = value
                            break
                        }
                        QrLoginState.EXPIRED -> {
                            _state.value = QrLoginState.EXPIRED
                            refreshQr()
                            break
                        }
                        else -> _state.value = value
                    }
                }
            }
    }

    /** 发送短信验证码（+86，11 位手机号）。 */
    fun sendSms(tel: String) {
        val phone = tel.trim()
        if (!phone.matches(Regex("""1\d{10}"""))) {
            _smsError.value = "请输入正确的 11 位手机号"
            return
        }
        if (_smsCountdown.value > 0 || _smsSending.value) return
        _smsError.value = null
        _smsSending.value = true
        viewModelScope.launch {
            runCatching { repository.smsSend(COUNTRY_CODE, phone) }
                .onSuccess { captchaKey ->
                    smsCaptchaKey = captchaKey
                    startSmsCountdown(60)
                }
                .onFailure { _smsError.value = describe(it) }
            _smsSending.value = false
        }
    }

    /** 提交短信验证码登录。成功后返回 true（调用方据此回退）。 */
    fun smsLogin(tel: String, code: String, onResult: (Boolean) -> Unit) {
        val phone = tel.trim()
        val captcha = code.trim()
        if (!phone.matches(Regex("""1\d{10}"""))) {
            _smsError.value = "请输入正确的 11 位手机号"
            onResult(false)
            return
        }
        if (captcha.length < 4) {
            _smsError.value = "请输入验证码"
            onResult(false)
            return
        }
        val captchaKey = smsCaptchaKey
        if (captchaKey == null) {
            _smsError.value = "请先获取验证码"
            onResult(false)
            return
        }
        _smsError.value = null
        _smsLoggingIn.value = true
        viewModelScope.launch {
            val result = runCatching { repository.smsLogin(COUNTRY_CODE, phone, captcha, captchaKey) }
            _smsLoggingIn.value = false
            result
                .onSuccess { onResult(true) }
                .onFailure {
                    _smsError.value = describe(it)
                    onResult(false)
                }
        }
    }

    private fun startSmsCountdown(seconds: Int) {
        _smsCountdown.value = seconds
        viewModelScope.launch {
            while (_smsCountdown.value > 0) {
                delay(1000L)
                _smsCountdown.value -= 1
            }
        }
    }

    private fun describe(t: Throwable?): String =
        when (t) {
            is BiliException.Api -> "接口错误 ${t.code}: ${t.messageText}"
            is BiliException.Network -> "网络异常，请检查连接"
            else -> t?.message ?: "未知错误"
        }

    private fun encodeQr(info: QrCodeInfo): Bitmap {
        val size = 420
        val bits =
            MultiFormatWriter().encode(
                info.url,
                BarcodeFormat.QR_CODE,
                size,
                size,
                mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 2),
            )
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (bits.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val COUNTRY_CODE = 86
    }
}
