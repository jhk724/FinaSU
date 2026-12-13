package me.weishu.kernelsu.activation

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** 本地授权状态：令牌、卡密、设备号、到期时间。 */
object LicenseStore {
    private const val PREFS_NAME = "kauth_license"
    private const val KEY_TOKEN = "token"
    private const val KEY_CARD_KEY = "card_key"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_EXPIRE_AT = "expire_at"
    private const val KEY_LAST_CHECK = "last_check"

    private val EXPIRE_FORMATS = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy/MM/dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd",
        "yyyy/MM/dd",
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 首次运行生成并持久化，之后保持不变；解绑/换机由服务端判定。 */
    fun deviceId(context: Context): String {
        val store = prefs(context)
        val existing = store.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString().replace("-", "")
        store.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun cardKey(context: Context): String? = prefs(context).getString(KEY_CARD_KEY, null)

    fun token(context: Context): String? = prefs(context).getString(KEY_TOKEN, null)

    fun expireAt(context: Context): String? = prefs(context).getString(KEY_EXPIRE_AT, null)

    fun lastCheck(context: Context): Long = prefs(context).getLong(KEY_LAST_CHECK, 0L)

    fun markChecked(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    fun saveSession(context: Context, token: String, cardKey: String, expireAt: String?) {
        prefs(context).edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_CARD_KEY, cardKey)
            .putString(KEY_EXPIRE_AT, expireAt)
            .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
            .apply()
    }

    fun clearSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_TOKEN)
            .remove(KEY_EXPIRE_AT)
            .remove(KEY_LAST_CHECK)
            .apply()
    }

    fun hasSession(context: Context): Boolean {
        val token = token(context)
        if (token.isNullOrBlank()) return false
        val expire = expireAt(context)
        if (expire.isNullOrBlank()) return true
        val parsed = parseExpire(expire) ?: return true
        return parsed.after(Date())
    }

    fun expireLabel(context: Context): String? = expireAt(context)?.takeIf { it.isNotBlank() }

    private fun parseExpire(raw: String): Date? {
        val trimmed = raw.trim()
        trimmed.toLongOrNull()?.let { millis ->
            if (millis <= 0L) return null
            return Date(if (millis < 10_000_000_000L) millis * 1000 else millis)
        }
        for (pattern in EXPIRE_FORMATS) {
            try {
                return SimpleDateFormat(pattern, Locale.ROOT).parse(trimmed)
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}
