package com.ahhhhhchiu.craftcompanion.ui.capture

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle

/**
 * 桌面快捷方式（Theme.NoDisplay）无界面跳板：
 * 拦截桌面 LAUNCHER 的系统级放大图标闪屏，以无动画透明方式直接拉起 QuickCaptureActivity。
 */
class QuickCaptureEntryActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        disableTransition()
        super.onCreate(savedInstanceState)

        val target = Intent(this, QuickCaptureActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        startActivity(target)
        finish()
        disableTransition()
    }

    private fun disableTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
