plugins {
    alias(libs.plugins.agp.app) apply false
    alias(libs.plugins.kotlin) apply false
    alias(libs.plugins.compose.compiler) apply false
}

extra["androidMinSdkVersion"] = 31
extra["androidTargetSdkVersion"] = 37
extra["androidCompileSdkVersion"] = 37
extra["androidCompileSdkVersionMinor"] = 0
extra["androidBuildToolsVersion"] = "37.0.0"
extra["androidCompileNdkVersion"] = libs.versions.ndk.get()
extra["androidSourceCompatibility"] = JavaVersion.VERSION_21
extra["androidTargetCompatibility"] = JavaVersion.VERSION_21
extra["managerVersionCode"] = getVersionCode()
extra["managerVersionName"] = getVersionName()

// Version comes from git when the checkout has it (CI, normal clones). Builds without git — a
// source tarball, a Windows box without git.exe — fall back to -PKSU_VERSION_CODE / -PKSU_VERSION_NAME
// so the module still configures instead of throwing.
fun gitOutput(vararg command: String): String? = runCatching {
    val process = Runtime.getRuntime().exec(command)
    val text = process.inputStream.bufferedReader().use { it.readText().trim() }
    if (process.waitFor() == 0) text.takeIf { it.isNotEmpty() } else null
}.getOrNull()

fun getVersionCode(): Int =
    (findProperty("KSU_VERSION_CODE") as String?)?.toIntOrNull()
        ?: gitOutput("git", "rev-list", "--count", "HEAD")?.toIntOrNull()?.let { 30000 + it }
        ?: 30000

fun getVersionName(): String =
    (findProperty("KSU_VERSION_NAME") as String?)
        ?: gitOutput("git", "describe", "--tags", "--always")
        ?: "v1.17-xk"
