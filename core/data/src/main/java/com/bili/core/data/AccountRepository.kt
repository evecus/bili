package com.bili.core.data

import com.bili.core.common.BiliException
import com.bili.core.model.AccountInfo
import com.bili.core.network.AccountApi
import com.bili.core.network.BiliHttpClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepository @Inject constructor(
    private val accountApi: AccountApi,
    private val http: BiliHttpClient,
) {
    private val _account = MutableStateFlow(AccountInfo())
    val account: StateFlow<AccountInfo> = _account.asStateFlow()

    val isLoggedIn: Boolean
        get() = http.cookies.hasSessData()

    /** 返回 true 表示登录态有效；未登录(-101) 返回 false，其它错误向上抛。 */
    suspend fun refresh(): Boolean {
        return try {
            val info = accountApi.accountInfo()
            _account.value = info.copy(isLogin = info.isLogin && http.cookies.hasSessData())
            _account.value.isLogin
        } catch (e: BiliException.Api) {
            if (e.code == -101) {
                _account.value = AccountInfo()
                false
            } else {
                throw e
            }
        }
    }

    suspend fun logout() {
        http.cookies.clearAll()
        http.invalidateWbiKeys()
        _account.value = AccountInfo()
    }

    /** 扫其他客户端二维码、替其确认授权登录，返回结果描述。 */
    suspend fun confirmQrLogin(raw: String): String = accountApi.confirmQrLogin(raw)
}
