package me.weishu.kernelsu.activation

import android.content.Context

enum class LicenseState { VALID, INVALID, UNREACHABLE, SKIPPED }

/**
 * 授权门禁 + 心跳。
 *
 * 冷启动时只要本地有未到期的令牌就放行（离线可用），随后由 [validateOnline]
 * 在后台做一次心跳；只有服务端明确回 1050 才收回授权，网络失败不打断使用。
 */
object LicenseManager {
    private const val HEARTBEAT_INTERVAL_MS = 10 * 60 * 1000L

    /** 入口门禁：主界面在渲染任何内容之前调用。 */
    fun hasAccess(context: Context): Boolean = LicenseStore.hasSession(context)

    suspend fun validateOnline(context: Context): LicenseState {
        val token = LicenseStore.token(context)
        if (token.isNullOrBlank()) return LicenseState.INVALID
        if (!LicenseStore.hasSession(context)) return LicenseState.INVALID
        val sinceLastCheck = System.currentTimeMillis() - LicenseStore.lastCheck(context)
        if (sinceLastCheck in 0 until HEARTBEAT_INTERVAL_MS) return LicenseState.SKIPPED
        return try {
            KauthClient.pong(token)
            LicenseStore.markChecked(context)
            LicenseState.VALID
        } catch (e: KauthAuthException) {
            LicenseStore.clearSession(context)
            LicenseState.INVALID
        } catch (e: KauthException) {
            LicenseState.UNREACHABLE
        } catch (e: Exception) {
            LicenseState.UNREACHABLE
        }
    }

    /** 激活成功后写入本地会话。 */
    fun rememberLogin(context: Context, cardKey: String, result: KauthLoginResult) {
        LicenseStore.saveSession(context, result.token, cardKey, result.expireAt)
    }
}
