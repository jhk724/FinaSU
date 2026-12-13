package me.weishu.kernelsu.activation

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import me.weishu.kernelsu.ui.MainActivity
import me.weishu.kernelsu.ui.theme.KernelSUTheme

/** 卡密验证页：独立的入口 Activity，验证通过后才放行主界面。 */
class ActivationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KernelSUTheme {
                ActivationScreen(
                    onActivated = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                )
            }
        }
    }
}
