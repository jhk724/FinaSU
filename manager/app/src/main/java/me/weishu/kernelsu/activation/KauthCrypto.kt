package me.weishu.kernelsu.activation

import android.util.Base64
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.X509EncodedKeySpec
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * kauth 的传输层加密：
 *  - 请求体：AES-128/ECB/ZeroPadding，Base64；
 *  - 签名：对 signTemplate 求 MD5，再用商户 RSA 公钥做 PKCS#1 加密，Base64；
 *  - 响应体：`data` 字段用同一把程序密钥 AES 解出 JSON。
 */
internal object KauthCrypto {
    private const val AES_BLOCK = 16

    fun aesEncrypt(plain: String, programSecret: String): String {
        val padded = zeroPad(plain.toByteArray(Charsets.UTF_8))
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(programSecret))
        return Base64.encodeToString(cipher.doFinal(padded), Base64.NO_WRAP)
    }

    fun aesDecrypt(cipherText: String, programSecret: String): String {
        val raw = Base64.decode(cipherText, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(programSecret))
        val plain = cipher.doFinal(raw)
        var end = plain.size
        while (end > 0 && plain[end - 1] == 0.toByte()) end--
        return String(plain, 0, end, Charsets.UTF_8)
    }

    fun md5Hex(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        for (byte in digest) {
            builder.append(String.format(Locale.ROOT, "%02x", byte.toInt() and 0xFF))
        }
        return builder.toString()
    }

    fun rsaEncryptBase64(md5Hex: String, publicKeyBase64: String): String {
        val keyBytes = Base64.decode(publicKeyBase64, Base64.DEFAULT)
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return Base64.encodeToString(
            cipher.doFinal(md5Hex.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP,
        )
    }

    private fun secretKey(programSecret: String): SecretKeySpec {
        val bytes = programSecret.toByteArray(Charsets.UTF_8)
        if (bytes.size != AES_BLOCK) {
            throw IllegalStateException("程序密钥必须是 16 字节，当前 ${bytes.size} 字节")
        }
        return SecretKeySpec(bytes, "AES")
    }

    private fun zeroPad(data: ByteArray): ByteArray {
        val remainder = data.size % AES_BLOCK
        if (remainder == 0) return data
        return data.copyOf(data.size + (AES_BLOCK - remainder))
    }
}
