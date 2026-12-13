package me.weishu.kernelsu.activation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 服务端明确返回的失败（msg 可直接展示给用户）。 */
open class KauthException(message: String) : Exception(message)

/** 令牌失效（code 1050），需要重新做卡密验证。 */
class KauthAuthException(message: String) : KauthException(message)

data class KauthLoginResult(
    val token: String,
    val expireAt: String?,
    val payload: JSONObject,
)

/**
 * kauth HTTP 客户端：所有请求都走「AES 加密请求体 + RSA 签名请求头」，
 * 成功响应的 `data` 再用程序密钥解出业务 JSON。
 */
object KauthClient {
    private const val PATH_KA_LOGIN = "/api/consumer/user/kaLogin"
    private const val PATH_PONG = "/api/consumer/user/pong"
    private const val PATH_USER_INFO = "/api/consumer/user/userInfo"
    private const val PATH_UNBIND_BY_KA = "/api/consumer/user/unbindDeviceKaPwd"

    private val JSON = "application/json;charset=utf-8".toMediaType()

    /** 卡密登录：成功即返回 access token 与（若服务端给出的）到期时间。 */
    suspend fun kaLogin(cardKey: String, deviceId: String): KauthLoginResult =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("kaPwd", cardKey)
                .put("deviceId", deviceId)
                .put("platformType", KauthConfig.PLATFORM)
                .toString()
            val payload = post(PATH_KA_LOGIN, body, token = null)
                ?: throw KauthException("服务器未返回验证结果，请稍后重试")
            val token = payload.optString("token").ifBlank {
                payload.optString("accessToken").ifBlank {
                    throw KauthException("验证结果缺少令牌，请检查程序配置")
                }
            }
            KauthLoginResult(token = token, expireAt = extractExpire(payload), payload = payload)
        }

    /** 心跳：会话仍有效时服务端返回成功；code 1050 表示需要重新验证。 */
    suspend fun pong(token: String): JSONObject? = withContext(Dispatchers.IO) {
        post(PATH_PONG, json = null, token = token)
    }

    /** 拉取当前用户/卡密信息（含到期时间），用于刷新界面展示。 */
    suspend fun userInfo(token: String): JSONObject? = withContext(Dispatchers.IO) {
        post(PATH_USER_INFO, json = null, token = token)
    }

    /** 未登录状态下用卡密解绑本机设备。 */
    suspend fun unbindDeviceByCardKey(cardKey: String, deviceId: String) =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("kaPwd", cardKey)
                .put("deviceId", deviceId)
                .toString()
            post(PATH_UNBIND_BY_KA, body, token = null)
            Unit
        }

    private fun post(path: String, json: String?, token: String?): JSONObject? {
        if (!KauthConfig.isConfigured) {
            throw KauthException("尚未配置 kauth 参数（程序ID / 程序密钥 / 商户公钥）")
        }

        val plainBody = json ?: ""
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val time = System.currentTimeMillis()
        val signTemplate = "url:$path\nbody:$plainBody\nnonce:$nonce\ntime:$time"
        val sign = KauthCrypto.rsaEncryptBase64(
            KauthCrypto.md5Hex(signTemplate),
            KauthConfig.merchantPublicKey,
        )
        val requestBody = if (plainBody.isEmpty()) {
            "".toRequestBody(JSON)
        } else {
            KauthCrypto.aesEncrypt(plainBody, KauthConfig.programSecret).toRequestBody(JSON)
        }

        val builder = Request.Builder()
            .url(KauthConfig.apiDomain + path)
            .header("Program-Id", KauthConfig.programId)
            .header("ka-nonce", nonce)
            .header("ka-time", time.toString())
            .header("ka-sign-type", "RSA")
            .header("ka-sign", sign)
            .post(requestBody)
        if (!token.isNullOrBlank()) builder.header("accesstoken", token)

        val text = try {
            ksuApp.okhttpClient.newCall(builder.build()).execute().use { response ->
                val body = response.body.string()
                if (body.isBlank()) {
                    throw KauthException("服务器无响应（HTTP ${response.code}）")
                }
                body
            }
        } catch (e: KauthException) {
            throw e
        } catch (e: IOException) {
            throw KauthException("网络连接失败，请检查网络后重试")
        }

        val envelope = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw KauthException("服务器响应格式异常，请稍后重试")
        }

        val code = envelope.optInt("code", -1)
        val success = envelope.optBoolean("success", code == 200)
        if (!success) {
            val msg = envelope.optString("msg").ifBlank { "验证失败（code=$code）" }
            if (code == 1050) throw KauthAuthException(msg)
            throw KauthException(msg)
        }

        val data = if (envelope.isNull("data")) "" else envelope.optString("data")
        if (data.isBlank() || data == "null") return null
        val decrypted = try {
            KauthCrypto.aesDecrypt(data, KauthConfig.programSecret)
        } catch (e: Exception) {
            throw KauthException("响应解密失败，请检查程序密钥是否与控制台一致")
        }
        return try {
            JSONObject(decrypted)
        } catch (e: Exception) {
            null
        }
    }

    private fun extractExpire(payload: JSONObject): String? {
        val keys = listOf(
            "expireTime", "expire", "expiredTime", "expireAt", "endTime",
            "kaExpireTime", "cardExpireTime", "vipExpireTime", "dueTime",
        )
        for (key in keys) {
            val value = payload.optString(key)
            if (value.isNotBlank() && value != "null") return value
        }
        val nested = payload.optJSONObject("userInfo") ?: payload.optJSONObject("kaInfo")
        if (nested != null) {
            for (key in keys) {
                val value = nested.optString(key)
                if (value.isNotBlank() && value != "null") return value
            }
        }
        return null
    }
}
