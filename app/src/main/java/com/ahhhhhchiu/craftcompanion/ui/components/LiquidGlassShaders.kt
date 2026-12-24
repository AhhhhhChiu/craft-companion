package com.ahhhhhchiu.craftcompanion.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect

/**
 * 1:1 移植自 FlClash prism_ui/shaders/liquid_glass.frag 的 Android 13+ AGSL 着色器集合。
 * 全部几何长度统一使用像素（px），直接对齐 AGSL fragCoord，避免 DPI 换算偏差。
 */
internal object LiquidGlassShaders {

    /**
     * 共享胶囊 SDF + 法线函数片段（AGSL 不支持 #include，直接拼接）。
     */
    private const val CAPSULE_SDF_HELPERS = """
        const float3 kLuma = float3(0.2126, 0.7152, 0.0722);
        const float kLine = 0.67;
        const float kLineCap = 0.298;
        const float kEndShade = 3.0;
        const float kPartReach = 10.0;
        const float kPartHold = 7.0;
        const float kRimTail = 4.5;

        float roundedBoxDistance(float2 p, float2 halfSize, float radius) {
            float2 q = abs(p) - halfSize + radius;
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
        }

        float2 roundedBoxNormal(float2 p, float2 halfSize, float radius) {
            float2 q = abs(p) - halfSize + radius;
            float2 n = (q.x > 0.0 && q.y > 0.0)
                ? normalize(q)
                : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
            return n * float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
        }
    """

    /**
     * 底栏玻璃胶囊底座（对齐 LiquidGlassStyle.pill）。
     * 输入 composable 为经过 Haze 模糊的胶囊纹理。
     */
    const val PILL_GLASS_AGSL = """
        uniform shader composable;
        uniform float2 uSize;
        uniform float uDensity;
        uniform float uIsDark;
        uniform float4 uGlow;

        $CAPSULE_SDF_HELPERS

        half4 main(float2 fragCoord) {
            float2 halfSize = max(uSize * 0.5, float2(1.0));
            float halfMinor = min(halfSize.x, halfSize.y);
            float2 centered = fragCoord - halfSize;

            float d = roundedBoxDistance(centered, halfSize, halfMinor);
            float inset = max(-d, 0.0);
            float2 normal = roundedBoxNormal(centered, halfSize, halfMinor);

            float bevel = max(min(11.0 * uDensity, halfMinor * 0.5), 1.0);
            float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
            float depth = min(12.0 * uDensity, halfMinor) * (1.0 - sqrt(max(1.0 - rise * rise, 0.0)));
            float2 shift = -normal * depth;

            float2 samplePos = clamp(fragCoord + shift, float2(0.5), max(uSize - 0.5, float2(0.5)));
            half4 baseH = composable.eval(samplePos);
            float4 base = float4(baseH);

            float alpha = max(base.a, 0.0);
            float3 color = base.rgb / max(alpha, 1e-4);

            // 提升背景透射饱和度与轻亮度调节
            float sat = mix(1.45, 1.38, uIsDark);
            float bright = mix(1.02, 1.04, uIsDark);
            color = mix(float3(dot(color, kLuma)), color, sat) * bright;

            // 玻璃底色（浅色温润白透、深色温润炭灰透）
            float3 tintRgb = mix(float3(0.97, 0.975, 0.99), float3(0.145, 0.145, 0.165), uIsDark);
            float tintAlpha = mix(0.56, 0.60, uIsDark);
            float coverage = alpha * (1.0 - tintAlpha) + tintAlpha;
            float3 glass = color * alpha * (1.0 - tintAlpha) + tintRgb * tintAlpha;

            // 上下镜面高光（窄带 + 柔尾 kRimTail = 4.5dp）
            float linePx = kLine * uDensity;
            float within = max(inset - linePx, 0.0);
            float rise2 = normal.y * normal.y;
            float lightFadePx = max(1.4 * uDensity, 1.0);
            float band = clamp(1.0 - within / lightFadePx, 0.0, 1.0);
            float tail = clamp(1.0 - within / (kRimTail * uDensity), 0.0, 1.0);
            float lightStrength = mix(0.52, 0.24, uIsDark);
            float shine = min(lightStrength * rise2 * mix(band, tail, 0.28), 1.0);
            glass += (float3(coverage) - glass) * shine;

            // 极细外轮廓暗线（kLine = 0.67dp）
            float line = clamp((linePx - inset) + 0.5, 0.0, 1.0);
            float darken = mix(0.24, 0.36, uIsDark);
            if (line > 0.0) {
                float4 under = float4(composable.eval(clamp(fragCoord, float2(0.5), max(uSize - 0.5, float2(0.5)))));
                float3 dark = max(under.rgb - kLineCap * under.a, 0.22 * under.rgb);
                glass = mix(glass, mix(under.rgb, dark, darken), line);
                coverage = mix(coverage, max(under.a, coverage), line * 0.6);
            }

            // 手指触摸内光晕
            if (uGlow.z > 0.001) {
                float2 toGlow = fragCoord - uGlow.xy;
                float reach = max(uGlow.w, 1.0);
                float glowFalloff = exp(-dot(toGlow, toGlow) / (reach * reach));
                float glowStrength = uGlow.z * mix(0.11, 0.14, uIsDark);
                glass += glowStrength * coverage * mix(glowFalloff, 1.0, 0.12);
            }

            // 胶囊边界抗锯齿裁剪
            float outerAlpha = clamp(0.5 - d, 0.0, 1.0);
            glass = min(glass, float3(coverage)) * outerAlpha;
            coverage *= outerAlpha;
            return half4(half3(glass), half(coverage));
        }
    """

    /**
     * 浮起透明玻璃水滴壳（对齐 LiquidGlassStyle.lens 的外凸折射分支 uOptics.x < 0.0）。
     * 输入 composable 为透镜区域内轻度模糊（约 2dp）的背景采样。
     */
    const val RAISED_LENS_AGSL = """
        uniform shader composable;
        uniform float2 uSize;
        uniform float uDensity;
        uniform float uLift;
        uniform float uIsDark;

        $CAPSULE_SDF_HELPERS

        half4 main(float2 fragCoord) {
            float lift = clamp(uLift, 0.0, 1.0);
            if (lift <= 0.001) {
                return half4(0.0);
            }

            float2 halfSize = max(uSize * 0.5, float2(1.0));
            float halfMinor = min(halfSize.x, halfSize.y);
            float2 centered = fragCoord - halfSize;

            float d = roundedBoxDistance(centered, halfSize, halfMinor);
            float inset = max(-d, 0.0);
            float2 normal = roundedBoxNormal(centered, halfSize, halfMinor);

            // iOS 27 外凸透镜折射：边缘向外拉扯，中心平滑归零
            float bevel = max(min(5.5 * uDensity, halfMinor * 0.5), 1.0);
            float outwardDepth = 4.3 * uDensity * lift;
            float2 shift = normal * outwardDepth
                * smoothstep(0.0, bevel, inset)
                * (1.0 - smoothstep(bevel, halfMinor, inset));

            float2 maxCoord = max(uSize - 0.5, float2(0.5));
            float2 baseCoord = clamp(fragCoord + shift, float2(0.5), maxCoord);
            float4 base = float4(composable.eval(baseCoord));

            // 边缘 RGB 棱镜色散（沿法线镜像切向 normal.yx 分离红蓝通道）
            float partReachPx = kPartReach * uDensity;
            float partHoldPx = kPartHold * uDensity;
            float dispersionPx = 6.0 * uDensity * lift;
            if (inset < partReachPx && dispersionPx > 0.01) {
                float2 part = normal.yx * 0.5 * dispersionPx
                    * (0.6 + 0.4 * abs(normal.y) * max(1.0 - inset / max(partHoldPx, 1.0), 0.0))
                    * (1.0 - smoothstep(partHoldPx, partReachPx, inset));
                float4 red = float4(composable.eval(clamp(fragCoord + shift + part, float2(0.5), maxCoord)));
                float4 blue = float4(composable.eval(clamp(fragCoord + shift - part, float2(0.5), maxCoord)));
                float widest = max(base.a, max(red.a, blue.a));
                base = float4(red.r, base.g, blue.b, widest);
            }

            float alpha = max(base.a, 0.0);
            float3 color = base.rgb / max(alpha, 1e-4);

            // 清透水滴饱和度与轻亮度提升
            color = mix(float3(dot(color, kLuma)), color, 1.35) * mix(1.04, 1.08, uIsDark);

            // 两端微暗增强水滴厚度与体积感
            color *= 1.0 - 0.045 * abs(normal.x) * exp(-inset / max(kEndShade * uDensity, 1.0));

            // 极轻玻璃底 tint（保持内部清透）
            float3 tintRgb = mix(float3(1.0, 1.0, 1.0), float3(0.85, 0.90, 1.0), uIsDark);
            float tintAlpha = mix(0.08, 0.06, uIsDark);
            float coverage = alpha * (1.0 - tintAlpha) + tintAlpha;
            float3 glass = color * alpha * (1.0 - tintAlpha) + tintRgb * tintAlpha;

            // 标志性 iOS 27 透镜上下镜面高光（左右端干净消隐）
            float linePx = kLine * uDensity;
            float within = max(inset - linePx, 0.0);
            float facing = smoothstep(0.65, 0.95, abs(normal.y));
            float band = clamp(1.0 - within / max(1.6 * uDensity, 1.0), 0.0, 1.0);
            float tail = clamp(1.0 - within / (kRimTail * uDensity), 0.0, 1.0);
            float rimStrength = mix(0.62, 0.34, uIsDark);
            float shine = min(rimStrength * facing * mix(band, tail, 0.32), 1.0);
            glass += (float3(coverage) - glass) * shine;

            // 极细暗边轮廓（让透明水滴边缘利落清晰）
            float line = clamp((linePx - inset) + 0.5, 0.0, 1.0);
            float darken = mix(0.20, 0.34, uIsDark);
            if (line > 0.0) {
                float4 under = float4(composable.eval(clamp(fragCoord, float2(0.5), maxCoord)));
                float3 dark = max(under.rgb - kLineCap * under.a, 0.22 * under.rgb);
                glass = mix(glass, mix(under.rgb, dark, darken), line);
                coverage = mix(coverage, max(under.a, coverage), line * 0.5);
            }

            float outerAlpha = clamp(0.5 - d, 0.0, 1.0) * lift;
            glass = min(glass, float3(coverage)) * outerAlpha;
            coverage *= outerAlpha;
            return half4(half3(glass), half(coverage));
        }
    """

    /**
     * 透镜内图标二次光学折射层（对齐 LiquidGlassStyle.lensContent）。
     * 输入 composable 为仅包含裁剪在 lensRect 内、已放大并染成高亮强调色的透明底图标层。
     */
    const val LENS_CONTENT_AGSL = """
        uniform shader composable;
        uniform float2 uSize;
        uniform float uDensity;
        uniform float uLift;

        $CAPSULE_SDF_HELPERS

        half4 main(float2 fragCoord) {
            float lift = clamp(uLift, 0.0, 1.0);
            float2 halfSize = max(uSize * 0.5, float2(1.0));
            float halfMinor = min(halfSize.x, halfSize.y);
            float2 centered = fragCoord - halfSize;

            float d = roundedBoxDistance(centered, halfSize, halfMinor);
            float inset = max(-d, 0.0);
            float2 normal = roundedBoxNormal(centered, halfSize, halfMinor);

            float bevel = max(min(11.2 * uDensity, halfMinor * 0.55), 1.0);
            float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
            float refraction = 13.0 * uDensity * lift;
            float depth = min(refraction, halfMinor * 0.9) * (1.0 - sqrt(max(1.0 - rise * rise, 0.0)));
            float2 shift = -normal * depth;

            float2 maxCoord = max(uSize - 0.5, float2(0.5));
            float4 base = float4(composable.eval(clamp(fragCoord + shift, float2(0.5), maxCoord)));

            // 透明底 RGB 通道色散：取三通道最大 alpha，确保无黑边伪影
            float partReachPx = kPartReach * uDensity;
            float partHoldPx = kPartHold * uDensity;
            float dispersionPx = 3.6 * uDensity * lift;
            float4 outCol = base;
            if (inset < partReachPx && dispersionPx > 0.01) {
                float2 part = normal.yx * 0.5 * dispersionPx
                    * (0.6 + 0.4 * abs(normal.y) * max(1.0 - inset / max(partHoldPx, 1.0), 0.0))
                    * (1.0 - smoothstep(partHoldPx, partReachPx, inset));
                float4 red = float4(composable.eval(clamp(fragCoord + shift + part, float2(0.5), maxCoord)));
                float4 blue = float4(composable.eval(clamp(fragCoord + shift - part, float2(0.5), maxCoord)));
                float maxA = max(base.a, max(red.a, blue.a));
                float3 rgb = float3(red.r, base.g, blue.b);
                outCol = float4(min(rgb, float3(maxA)), maxA);
            }

            float outerAlpha = clamp(0.5 - d, 0.0, 1.0);
            float a = clamp(outCol.a * outerAlpha, 0.0, 1.0);
            float3 rgb = min(outCol.rgb * outerAlpha, float3(a));
            return half4(half3(rgb), half(a));
        }
    """

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun createRuntimeShaderEffect(
        shader: RuntimeShader
    ): ComposeRenderEffect? = runCatching {
        RenderEffect.createRuntimeShaderEffect(shader, "composable").asComposeRenderEffect()
    }.getOrNull()
}

@Composable
internal fun rememberLiquidGlassShader(source: String): RuntimeShader? {
    return remember(source) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(source) }.getOrNull()
        } else {
            null
        }
    }
}
