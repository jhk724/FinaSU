package me.weishu.kernelsu.activation

import me.weishu.kernelsu.BuildConfig

/**
 * kauth 网络验证所需的全部参数。
 *
 * 真实值来自 `manager/kauth.properties`（构建期由 Gradle 注入 BuildConfig），
 * 缺省值为占位符，未配置时卡密界面会给出明确提示而不是静默失败。
 */
object KauthConfig {
    const val PLATFORM = "android"

    /** 接入点：[api.kauth.cn] 主站，[api.verifyhub.cn] 备站。 */
    val apiDomain: String
        get() = BuildConfig.KAUTH_API_DOMAIN.ifBlank { "https://invalid.local/" }.trimEnd('/')

    /** 控制台 → 程序列表 → 程序ID。 */
    val programId: String
        get() = BuildConfig.KAUTH_PROGRAM_ID.trim()

    /** 控制台 → 程序列表 → 程序密钥（AES-128，16 字节）。 */
    val programSecret: String
        get() = BuildConfig.KAUTH_PROGRAM_SECRET.trim()

    /** 控制台 → 系统设置 → 密钥配置 → RSA 公钥（PKCS#8，Base64 主体；带 PEM 头尾也可以）。 */
    val merchantPublicKey: String
        get() = BuildConfig.KAUTH_MERCHANT_PUBLIC_KEY
            .replace(Regex("-----(BEGIN|END)[^-]*-----"), "")
            .replace(Regex("\\s"), "")

    /** 购买/获取卡密的页面，留空则界面不显示该入口。 */
    val cardKeyUrl: String
        get() = BuildConfig.KAUTH_CARDKEY_URL.trim()

    val isConfigured: Boolean
        get() = programId.isNotBlank() &&
            programSecret.toByteArray(Charsets.UTF_8).size == 16 &&
            merchantPublicKey.length > 64
}
