package com.gzmtuview.ui.glass

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.BackdropPipeline
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlurEffect

/**
 * 考试/成绩长卡与登录输入卡共用的磨砂玻璃管线：textureBlur 同款效果
 * （60dp 模糊 + 颜色混合层），但允许超长元素单遍直绘 —— textureBlur 默认
 * 要求离屏合成，元素高度超过 Miuix 的 4096px 纹理上限后表面会按 4096px
 * 分块回放，成绩长卡的接缝在卡内是一条可见横线。登录卡尺寸远小于该阈值，
 * 直绘同样安全，两边共用保证观感一致。
 */
internal data class CardGlassPipeline(
    override val shape: Shape,
    private val colors: BlurColors,
    private val blurRadius: Float = 60f,
) : BackdropPipeline {
    override fun configureEffects(scope: BackdropEffectScope) {
        scope.textureBlurEffect(blurRadiusX = blurRadius, blurRadiusY = blurRadius, colors = colors)
    }

    override fun requiresOffscreenCompositing(size: Size, density: Density): Boolean = false
}

/**
 * 卡面混合色（Nexio「关于应用」配方）：深色先压一层黑 SrcOver 再叠
 * Luminosity/PlusDarker；浅色用 Overlay 蓝 + HardLight 白拉回局部对比度。
 */
@Composable
internal fun rememberCardBlurColors(): BlurColors {
    val dark = isSystemInDarkTheme()
    val blendEntries = remember(dark) {
        if (dark) {
            listOf(
                BlendColorEntry(Color.Black.copy(alpha = 0.42f), BlurBlendMode.SrcOver),
                BlendColorEntry(Color(0x4DA9A9A9), BlurBlendMode.Luminosity),
                BlendColorEntry(Color(0x1A9C9C9C), BlurBlendMode.PlusDarker),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
                BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
            )
        }
    }
    return BlurDefaults.blurColors(blendColors = blendEntries)
}