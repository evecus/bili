package com.bili.feature.my.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.common.AppLog
import com.bili.core.data.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ScanUiState {
    /** 相机扫码中。 */
    data object Scanning : ScanUiState

    /** 已识别二维码，正在确认授权。 */
    data object Confirming : ScanUiState

    /** 授权成功。 */
    data class Done(val message: String) : ScanUiState

    /** 授权失败。 */
    data class Failed(val message: String) : ScanUiState
}

@HiltViewModel
class QrScanViewModel
    @Inject
    constructor(
        private val repository: AccountRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow<ScanUiState>(ScanUiState.Scanning)
        val state: StateFlow<ScanUiState> = _state.asStateFlow()

        /** 防止同一帧/连续帧重复确认。 */
        private var handled = false

        fun onQrScanned(raw: String) {
            if (handled) return
            handled = true
            _state.value = ScanUiState.Confirming
            viewModelScope.launch {
                runCatching { repository.confirmQrLogin(raw) }
                    .onSuccess { msg ->
                        AppLog.i("QrScan", "扫码授权成功: $msg")
                        _state.value = ScanUiState.Done(msg)
                    }
                    .onFailure {
                        AppLog.w("QrScan", "扫码授权失败", it)
                        _state.value = ScanUiState.Failed(it.message ?: "授权失败")
                    }
            }
        }

        /** 失败后允许重扫。 */
        fun resetToScanning() {
            handled = false
            _state.value = ScanUiState.Scanning
        }
    }
