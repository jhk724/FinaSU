package me.weishu.kernelsu.activation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R

private data class ActivationStatus(val text: String, val isError: Boolean)

/**
 * 全屏卡密验证界面（不是弹窗）：
 * 首次进入必须通过 kauth 卡密登录，成功后写入 token，才允许进入主界面。
 */
@Composable
fun ActivationScreen(onActivated: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val deviceId = remember(context) { LicenseStore.deviceId(context) }

    var cardKey by rememberSaveable { mutableStateOf(LicenseStore.cardKey(context).orEmpty()) }
    var revealKey by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<ActivationStatus?>(null) }

    fun activate(rawKey: String) {
        val key = rawKey.trim()
        if (busy) return
        if (key.isEmpty()) {
            status = ActivationStatus("请先输入卡密", true)
            return
        }
        scope.launch {
            busy = true
            status = null
            try {
                val result = KauthClient.kaLogin(key, deviceId)
                LicenseManager.rememberLogin(context, key, result)
                status = ActivationStatus("验证成功，正在进入…", false)
                onActivated()
            } catch (t: Throwable) {
                status = ActivationStatus(t.message ?: "验证失败，请稍后重试", true)
            } finally {
                busy = false
            }
        }
    }

    fun unbind() {
        val key = cardKey.trim()
        if (busy) return
        if (key.isEmpty()) {
            status = ActivationStatus("请先输入卡密", true)
            return
        }
        scope.launch {
            busy = true
            status = null
            try {
                KauthClient.unbindDeviceByCardKey(key, deviceId)
                LicenseStore.clearSession(context)
                status = ActivationStatus("已解绑本机，可换用其他卡密或重新激活", false)
            } catch (t: Throwable) {
                status = ActivationStatus(t.message ?: "解绑失败，请稍后重试", true)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val saved = LicenseStore.cardKey(context)
        if (!saved.isNullOrBlank()) {
            if (cardKey.isBlank()) cardKey = saved
            if (!LicenseStore.hasSession(context)) activate(saved)
        }
    }

    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.surface,
                        colors.surfaceContainerLow,
                        colors.surfaceContainer,
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                // The adaptive launcher icon is an XML drawable; painterResource only accepts
                // vectors or raster assets, so the splash PNG is used here instead.
                painter = painterResource(R.mipmap.ic_launcher_splash_default),
                contentDescription = null,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(26.dp))

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.surfaceContainerHigh),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.primary)
                        Text(text = "卡密验证", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = "请输入卡密完成激活，验证通过后会自动进入主界面。卡密与设备绑定，换机需要先在后台解绑。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = cardKey,
                        onValueChange = {
                            cardKey = it
                            if (status?.isError == true) status = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        singleLine = true,
                        label = { Text("卡密") },
                        placeholder = { Text("例如 ABCD-EFGH-IJKL-MNOP") },
                        shape = RoundedCornerShape(16.dp),
                        visualTransformation = if (revealKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                        trailingIcon = {
                            IconButton(onClick = { revealKey = !revealKey }) {
                                Icon(
                                    imageVector = if (revealKey) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (revealKey) "隐藏卡密" else "显示卡密",
                                )
                            }
                        },
                    )
                    Button(
                        onClick = { activate(cardKey) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        enabled = cardKey.isNotBlank() && !busy,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current,
                            )
                        } else {
                            Text(text = "激活并进入", fontWeight = FontWeight.Medium)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { unbind() }, enabled = !busy && cardKey.isNotBlank()) {
                            Text("解绑本机")
                        }
                        if (KauthConfig.cardKeyUrl.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    runCatching { uriHandler.openUri(KauthConfig.cardKeyUrl) }
                                },
                                enabled = !busy,
                            ) {
                                Text("获取卡密")
                            }
                        }
                    }
                    status?.let { current ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (current.isError) {
                                    Icons.Rounded.WarningAmber
                                } else {
                                    Icons.Rounded.VerifiedUser
                                },
                                contentDescription = null,
                                tint = if (current.isError) colors.error else colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = current.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (current.isError) colors.error else colors.onSurfaceVariant,
                            )
                        }
                    }
                    if (!KauthConfig.isConfigured) {
                        TextButton(
                            onClick = onActivated,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy,
                        ) {
                            Text("跳过（未配置参数，仅预览界面）")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "设备信息",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    SelectionContainer {
                        Text(
                            text = deviceId,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    val expire = LicenseStore.expireLabel(context)
                    if (!expire.isNullOrBlank()) {
                        Text(
                            text = "当前授权到期：$expire",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!KauthConfig.isConfigured) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "开发者提示：未检测到有效的 kauth 配置。请在 manager/kauth.properties 填写程序ID、程序密钥（16 字节）和 RSA 公钥后重新构建。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "本应用由 Kauth 网络验证保护",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
