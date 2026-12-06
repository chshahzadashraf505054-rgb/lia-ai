package com.Lia.assistant.ui.fx

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.ui.components.NovaOrb
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaOrbStyle
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion

private const val LIA_ORB_AGSL = """
uniform float uTime;
uniform float2 uResolution;
uniform float3 uCoreColor;
uniform float3 uRimColor;
uniform float3 uHaloColor;
uniform float uAmplitude;
uniform float2 uTilt;
uniform float uSpeed;
uniform float uErrorDim;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i + float2(0.0, 0.0)), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    float2 shift = float2(100.0, 100.0);
    float s = sin(0.5);
    float c = cos(0.5);
    for (int i = 0; i < 3; i++) {
        v += a * noise(p);
        p = float2(c * p.x - s * p.y, s * p.x + c * p.y) * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float minDim = min(uResolution.x, uResolution.y);
    float2 uv = (fragCoord - 0.5 * uResolution) / max(minDim * 0.34, 1.0);
    float r = length(uv);

    float breathe = sin(uTime * 1.6) * 0.028;
    float targetR = 1.0 + breathe + uAmplitude * 0.14;

    // Soft halo outside sphere
    float halo = exp(-max(r - targetR * 0.82, 0.0) * 2.4) * (0.48 + uAmplitude * 0.35) * uErrorDim;
    float3 col = uHaloColor * halo;

    if (r < targetR) {
        float2 sUv = uv / targetR;
        float z = sqrt(max(0.0, 1.0 - dot(sUv, sUv)));
        float3 normal = normalize(float3(sUv.x, -sUv.y, z));

        float3 lightDir = normalize(float3(0.42 + uTilt.x * 0.55, 0.55 + uTilt.y * 0.55, 0.72));
        float diffuse = max(dot(normal, lightDir), 0.0);
        float3 halfVec = normalize(lightDir + float3(0.0, 0.0, 1.0));
        float spec = pow(max(dot(normal, halfVec), 0.0), 34.0);
        float fresnel = pow(1.0 - max(normal.z, 0.0), 2.8);

        float ang = uTime * 0.35 * uSpeed;
        float ca = cos(ang);
        float sa = sin(ang);
        float2 rotUv = float2(sUv.x * ca - sUv.y * sa, sUv.x * sa + sUv.y * ca);
        float energy = fbm(rotUv * 2.6 + float2(uTime * 0.25 * uSpeed, -uTime * 0.18 * uSpeed));

        float3 inner = mix(uCoreColor, uRimColor, energy);
        inner *= (0.48 + 0.65 * diffuse + uAmplitude * 0.42);
        inner += uRimColor * fresnel * (0.88 + uAmplitude * 0.35);
        inner += float3(1.0, 0.98, 0.94) * spec * 0.85;
        inner *= uErrorDim;

        float edgeAA = smoothstep(targetR, targetR - 0.025, r);
        col = mix(col, inner, edgeAA);
        float outAlpha = clamp(max(edgeAA, halo), 0.0, 1.0);
        return half4(col, outAlpha);
    }

    return half4(col, clamp(halo, 0.0, 1.0));
}
"""

@Composable
fun LiaOrb3D(
  state: NovaOrbState,
  size: Dp = 180.dp,
  amplitude: Float = 0f,
  style: NovaOrbStyle = NovaOrbStyle.NOVA,
  assistantName: String = AssistantBrand.NAME,
  modifier: Modifier = Modifier,
) {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || style != NovaOrbStyle.NOVA) {
    NovaOrb(
      state = state,
      style = style,
      size = size,
      amplitude = amplitude,
      assistantName = assistantName,
      modifier = modifier,
    )
    return
  }

  LiaOrb3DAgsl(
    state = state,
    size = size,
    amplitude = amplitude,
    assistantName = assistantName,
    modifier = modifier,
  )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LiaOrb3DAgsl(
  state: NovaOrbState,
  size: Dp,
  amplitude: Float,
  assistantName: String,
  modifier: Modifier,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val tilt by rememberDeviceTilt(enabled = !reducedMotion)

  val shader = remember {
    try {
      RuntimeShader(LIA_ORB_AGSL)
    } catch (_: Throwable) {
      null
    }
  }

  if (shader == null) {
    NovaOrb(
      state = state,
      style = NovaOrbStyle.NOVA,
      size = size,
      amplitude = amplitude,
      assistantName = assistantName,
      modifier = modifier,
    )
    return
  }

  var elapsedSec by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      elapsedSec = 0f
      return@LaunchedEffect
    }
    var startNs = 0L
    while (true) {
      withFrameNanos { frameNs ->
        if (startNs == 0L) startNs = frameNs
        elapsedSec = (frameNs - startNs) / 1_000_000_000f
      }
    }
  }

  val (core, rim, halo, speed, dim) = when (state) {
    NovaOrbState.IDLE -> OrbShaderPalette(colors.lotus, Color(0xFF8B5CF6), colors.lotus, 0.8f, 1.0f)
    NovaOrbState.LISTENING -> OrbShaderPalette(colors.lagoon, Color(0xFF82FFF3), colors.lagoon, 1.15f, 1.0f)
    NovaOrbState.THINKING -> OrbShaderPalette(colors.accent, colors.lotus, colors.accent, 2.3f, 1.0f)
    NovaOrbState.SPEAKING -> OrbShaderPalette(colors.accent, colors.lotus, colors.accentSecondary, 1.6f, 1.0f)
    NovaOrbState.CONNECTING -> OrbShaderPalette(colors.warning, colors.accentSecondary, colors.warning, 0.9f, 0.95f)
    NovaOrbState.ERROR -> OrbShaderPalette(colors.error, Color(0xFF991B2B), colors.error, 0.4f, 0.58f)
  }

  val brush = remember(shader) { ShaderBrush(shader) }
  val stateLabel = state.name.lowercase()
  val amp = amplitude.coerceIn(0f, 1f)

  Canvas(
    modifier = modifier
      .size(size)
      .semantics {
        contentDescription = "$assistantName status: $stateLabel"
      },
  ) {
    shader.setFloatUniform("uTime", if (reducedMotion) 0f else elapsedSec)
    shader.setFloatUniform("uResolution", this.size.width, this.size.height)
    shader.setFloatUniform("uCoreColor", core.red, core.green, core.blue)
    shader.setFloatUniform("uRimColor", rim.red, rim.green, rim.blue)
    shader.setFloatUniform("uHaloColor", halo.red, halo.green, halo.blue)
    shader.setFloatUniform("uAmplitude", amp)
    shader.setFloatUniform("uTilt", if (reducedMotion) 0f else tilt.first, if (reducedMotion) 0f else tilt.second)
    shader.setFloatUniform("uSpeed", speed)
    shader.setFloatUniform("uErrorDim", dim)

    drawRect(brush = brush)
  }
}

private data class OrbShaderPalette(
  val core: Color,
  val rim: Color,
  val halo: Color,
  val speed: Float,
  val dim: Float,
)
