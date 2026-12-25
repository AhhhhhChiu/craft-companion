package com.ahhhhhchiu.craftcompanion.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.ahhhhhchiu.craftcompanion.R
import com.ahhhhhchiu.craftcompanion.data.local.AppLogoStyle
import com.ahhhhhchiu.craftcompanion.data.local.SettingsStore
import com.ahhhhhchiu.craftcompanion.ui.widget.QuickCaptureWidgetProvider

data class LogoStyleSpec(
    val style: AppLogoStyle,
    val mainAliasClass: String,
    val defaultEnabled: Boolean,
    @DrawableRes val widgetMarkRes: Int,
    @DrawableRes val watermarkCardRes: Int,
    @DrawableRes val watermarkWideRes: Int
)

object AppIconManager {

    private val specs: List<LogoStyleSpec> = listOf(
        LogoStyleSpec(
            style = AppLogoStyle.OCEAN,
            mainAliasClass = "com.ahhhhhchiu.craftcompanion.MainLauncherOcean",
            defaultEnabled = true,
            widgetMarkRes = R.drawable.ic_widget_craft_mark,
            watermarkCardRes = R.drawable.ic_widget_e3_watermark_card,
            watermarkWideRes = R.drawable.ic_widget_e3_watermark_wide
        ),
        LogoStyleSpec(
            style = AppLogoStyle.GLACIER,
            mainAliasClass = "com.ahhhhhchiu.craftcompanion.MainLauncherGlacier",
            defaultEnabled = false,
            widgetMarkRes = R.drawable.ic_widget_craft_mark,
            watermarkCardRes = R.drawable.ic_widget_e3_watermark_card,
            watermarkWideRes = R.drawable.ic_widget_e3_watermark_wide
        ),
        LogoStyleSpec(
            style = AppLogoStyle.AMBER,
            mainAliasClass = "com.ahhhhhchiu.craftcompanion.MainLauncherAmber",
            defaultEnabled = false,
            widgetMarkRes = R.drawable.ic_widget_craft_mark_amber,
            watermarkCardRes = R.drawable.ic_widget_e3_watermark_card_amber,
            watermarkWideRes = R.drawable.ic_widget_e3_watermark_wide_amber
        ),
        LogoStyleSpec(
            style = AppLogoStyle.INK,
            mainAliasClass = "com.ahhhhhchiu.craftcompanion.MainLauncherInk",
            defaultEnabled = false,
            widgetMarkRes = R.drawable.ic_widget_craft_mark_ink,
            watermarkCardRes = R.drawable.ic_widget_e3_watermark_card_ink,
            watermarkWideRes = R.drawable.ic_widget_e3_watermark_wide_ink
        )
    )

    fun specFor(style: AppLogoStyle): LogoStyleSpec =
        specs.firstOrNull { it.style == style } ?: specs.first()

    /**
     * 切换桌面「Craftlet」主图标，并同步刷新桌面小组件微标与水印。
     * 严格遵循「先启用目标 alias，再禁用其余 alias」顺序，防止任意时刻桌面丢失入口。
     */
    fun applyLauncherIcon(context: Context, target: AppLogoStyle) {
        val appContext = context.applicationContext
        SettingsStore.saveWidgetLogoStyle(appContext, target)

        val pm = appContext.packageManager
        val targetSpec = specFor(target)

        setEnabledIfNeeded(pm, appContext.packageName, targetSpec.mainAliasClass, targetSpec.defaultEnabled, true)

        specs.filter { it.style != target }.forEach { spec ->
            setEnabledIfNeeded(pm, appContext.packageName, spec.mainAliasClass, spec.defaultEnabled, false)
        }

        QuickCaptureWidgetProvider.refreshAll(appContext)
    }

    private fun setEnabledIfNeeded(
        pm: PackageManager,
        packageName: String,
        className: String,
        defaultEnabled: Boolean,
        shouldEnable: Boolean
    ) {
        val component = ComponentName(packageName, className)
        val currentState = pm.getComponentEnabledSetting(component)
        val isCurrentlyEnabled = when (currentState) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            else -> defaultEnabled
        }
        if (isCurrentlyEnabled == shouldEnable) return

        val newState = if (shouldEnable) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        pm.setComponentEnabledSetting(component, newState, PackageManager.DONT_KILL_APP)
    }
}
