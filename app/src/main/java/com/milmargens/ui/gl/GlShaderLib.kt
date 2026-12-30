package com.milmargens.ui.gl

import android.opengl.GLES30
import android.util.Log

/**
 * OpenGL ES 3.00 Shader Library for Mil Margens 3D Living Planet Engine.
 *
 * Features crisp, lightweight world-space procedural texturing in every fragment shader:
 * - Stylized painterly grass grain, fine golden beach sand, stratified cliff rock, and alpine snow.
 * - Razor-sharp per-pixel territory frontier ring (no smeared jagged vertex stripes).
 * - Silky directional animated ocean/river water with subtle shallow caustics and soft shore surf.
 * - Architectural masonry/roof micro-detail and grounded contact AO on all 3D models.
 */
internal object GlShaderLib {
    private const val TAG = "MilMargensGL"

    private const val PLANET_CURVE_GLSL = """
vec3 applyPlanetCurve(vec3 wp, vec2 camTarget, float planetR) {
    vec2 d = wp.xz - camTarget;
    float d2 = dot(d, d);
    float maxD2 = planetR * planetR * 0.84;
    float clampedD2 = min(d2, maxD2);
    float drop = planetR - sqrt(max(0.0001, planetR * planetR - clampedD2));
    if (d2 > maxD2) {
        drop += (sqrt(d2) - sqrt(maxD2)) * 1.15;
    }
    return vec3(wp.x, wp.y - drop, wp.z);
}
"""

    private const val FAST_NOISE_GLSL = """
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm2(vec2 p) {
    return 0.65 * vnoise(p) + 0.35 * vnoise(p * 2.17 + vec2(13.4, 7.1));
}
"""

    // -------------------------------------------------------------------------
    // 1. COSMIC SKY + ATMOSPHERIC GLOW SHADER (Fullscreen Triangle)
    // -------------------------------------------------------------------------
    private const val SKY_VERT = """#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.9999, 1.0);
}
"""

    private const val SKY_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
uniform float uDusk;
uniform float uTime;
uniform float uZoom;
uniform float uSeason;
uniform float uLightning;
uniform vec2 uSolarPosition;
uniform float uAsh;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    float y = clamp(vUv.y, 0.0, 1.0);

    vec3 dayZenith   = vec3(0.06, 0.19, 0.38);
    vec3 dayHorizon  = vec3(0.32, 0.68, 0.84);
    vec3 duskZenith  = vec3(0.02, 0.05, 0.14);
    vec3 duskHorizon = vec3(0.18, 0.25, 0.42);

    if (uSeason > 2.5) {
        dayHorizon = mix(dayHorizon, vec3(0.48, 0.64, 0.72), 0.32);
    } else if (uSeason > 1.5) {
        dayHorizon = mix(dayHorizon, vec3(0.54, 0.74, 0.76), 0.20);
    }

    vec3 zenith = mix(dayZenith, duskZenith, uDusk);
    vec3 horizon = mix(dayHorizon, duskHorizon, uDusk);
    vec3 sky = mix(horizon, zenith, smoothstep(0.10, 0.88, y));

    // Turquoise atmospheric rim halo
    vec2 cOff = vec2((vUv.x - 0.5) * 1.15, vUv.y - 0.32);
    float radDiff = abs(length(cOff) - 0.42);
    float atmoBand = max(0.0, 1.0 - radDiff * 3.8);
    atmoBand = atmoBand * atmoBand * (0.42 + (1.0 - clamp(uZoom * 0.45, 0.0, 0.7)) * 0.38);
    sky += mix(vec3(0.36, 0.86, 0.96), vec3(0.24, 0.58, 0.92), uDusk) * atmoBand * 0.32;

    // Warm sun/dawn glow
    vec2 sOff = (vUv - uSolarPosition) * vec2(1.0, 1.0);
    float sunGlow = max(0.0, 1.0 - dot(sOff, sOff) * 5.2);
    float daylight = smoothstep(0.13, 0.37, uSolarPosition.y);
    float disc = 1.0 - smoothstep(0.015, 0.026, length(sOff));
    sky += mix(vec3(1.0, 0.93, 0.75), vec3(1.0, 0.56, 0.26), uDusk) *
        (sunGlow * sunGlow * 0.22 + disc * 0.8) * daylight;

    // Subtle crisp stars in upper cosmos
    if (y > 0.42) {
        float starMask = smoothstep(0.42, 0.90, y) * (0.25 + uDusk * 0.75);
        vec2 scaled = vUv * vec2(96.0, 56.0);
        float h = hash21(floor(scaled));
        if (h > 0.982) {
            vec2 cell = fract(scaled) - 0.5;
            float d2 = dot(cell, cell);
            float star = max(0.0, 1.0 - d2 * 16.0) * starMask;
            sky += vec3(0.92, 0.97, 1.0) * star;
        }
    }

    sky = mix(sky, vec3(0.37, 0.31, 0.28) * (1.0 - uDusk * 0.52), uAsh * (0.65 - y * 0.28));
    sky += vec3(0.75, 0.88, 1.0) * uLightning * 0.32;
    fragColor = vec4(sky, 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 2. 3D CRISP PROCEDURALLY TEXTURED TERRAIN SHADER
    // -------------------------------------------------------------------------
    private const val TERRAIN_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aColor; // rgb = biome tint, a = baked AO
layout(location = 3) in vec4 aMeta;  // x = lensValue (0..1), y = hazardCode, z = oreFlag, w = unused

uniform mat4 uViewProj;
uniform vec2 uCamTarget;
uniform float uPlanetR;

out vec3 vWorldPos;
out vec3 vNormal;
out vec4 vColor;
out vec4 vMeta;
out float vCurvedDist;

$PLANET_CURVE_GLSL

void main() {
    vec3 curved = applyPlanetCurve(aPos, uCamTarget, uPlanetR);
    vWorldPos = aPos;
    vNormal = normalize(aNormal);
    vColor = aColor;
    vMeta = aMeta;
    vCurvedDist = length(aPos.xz - uCamTarget);
    gl_Position = uViewProj * vec4(curved, 1.0);
}
"""

    private const val TERRAIN_FRAG = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec4 vColor;
in vec4 vMeta;
in float vCurvedDist;

uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform highp sampler2D uShadowHeights;
uniform float uTemperatureOffset;
uniform float uLensAccessibility;
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform float uDusk;
uniform float uTime;
uniform float uLensMode;
uniform float uLightning;
uniform float uPlanetR;
uniform vec3 uPlayerBorder; // xy = plazaXZ, z = radius
uniform int uLanternCount;
uniform vec4 uLanterns[6];  // xyz = worldPos, w = invRadiusSq

out vec4 fragColor;

$FAST_NOISE_GLSL

void main() {
    vec3 N = normalize(vNormal);
    vec3 L = normalize(uSunDir);

    // Multi-scale crisp procedural ground texture (eliminates blurry vertex play-doh!)
    float nMacro = fbm2(vWorldPos.xz * 0.55);
    float nMid   = vnoise(vWorldPos.xz * 2.4);
    float nFine  = vnoise(vWorldPos.xz * 8.5);
    float steep  = clamp(1.0 - N.y, 0.0, 1.0);

    // Start from biome palette color with crisp painted grass/soil micro-variation
    vec3 baseCol = vColor.rgb;
    float grassDetail = (nMid - 0.5) * 0.14 + (nFine - 0.5) * 0.10;
    baseCol *= (0.94 + nMacro * 0.14 + grassDetail);

    // Per-pixel crisp golden sand beach near waterline (water Y = 0.72)
    float sandMask = smoothstep(1.08, 0.78, vWorldPos.y + (nMid - 0.5) * 0.12);
    vec3 sandCol = vec3(0.89, 0.81, 0.58) * (0.93 + nFine * 0.15);
    baseCol = mix(baseCol, sandCol, sandMask);

    // Wet darker sand right at water's edge
    float wetSand = smoothstep(0.86, 0.68, vWorldPos.y);
    baseCol *= mix(1.0, 0.78, wetSand);

    // Per-pixel razor-sharp stratified mountain cliff rock (NO blurry mud streaks!)
    float rockMask = smoothstep(0.13, 0.27, steep + (nMid - 0.5) * 0.05);
    float strata = 0.88 + 0.14 * sin(vWorldPos.y * 8.5 + nMacro * 3.0);
    vec3 rockDark = vec3(0.42, 0.41, 0.39);
    vec3 rockLight = vec3(0.64, 0.61, 0.55);
    vec3 rockCol = mix(rockDark, rockLight, nMid * 0.65 + nFine * 0.35) * strata;
    baseCol = mix(baseCol, rockCol, rockMask);

    // Per-pixel crisp alpine snowcaps on high summits & gentle upper ridges
    float snowHeight = smoothstep(3.65, 4.30, vWorldPos.y + (nMacro - 0.5) * 0.45);
    float snowFlat = smoothstep(0.46, 0.18, steep);
    float snowMask = snowHeight * snowFlat;
    vec3 snowCol = vec3(0.93, 0.96, 0.99) * (0.96 + nFine * 0.05);
    baseCol = mix(baseCol, snowCol, snowMask);

    // Subtle crisp mineral/ore flecks on ore tiles
    if (vMeta.z > 0.5 && nFine > 0.64) {
        baseCol = mix(baseCol, vec3(0.86, 0.52, 0.22), 0.55);
    }

    // Subtle micro normal perturbation so sunlight catches grass tufts & cliff cracks!
    vec3 microN = normalize(N + vec3((nFine - 0.5) * 0.18, 0.0, (nMid - 0.5) * 0.18));

    // Razor-sharp per-pixel dashed kingdom frontier border (only above water!)
    if (vWorldPos.y > 0.74 && uPlayerBorder.z > 1.0) {
        vec2 dp = vWorldPos.xz - uPlayerBorder.xy;
        float dist = length(dp);
        float ringDist = abs(dist - uPlayerBorder.z);
        if (ringDist < 0.22) {
            float angle = atan(dp.y, dp.x);
            float dash = step(0.32, fract(angle * 10.0));
            float lineAlpha = (1.0 - smoothstep(0.08, 0.22, ringDist)) * dash * 0.65;
            baseCol = mix(baseCol, vec3(0.16, 0.92, 0.80), lineAlpha);
        }
    }

    // Data Lens GPU Overlay (colorblind-safe tint + diagonal hatching)
    if (uLensMode > 0.5) {
        float lv = clamp(vMeta.x + (uLensMode > 7.5 && uLensMode < 8.5 ? uTemperatureOffset : 0.0), 0.0, 1.0);
        float hatch = step(0.55, fract((vWorldPos.x + vWorldPos.z) * 0.85));
        vec3 lensCol = baseCol;
        if (uLensMode < 1.5) {
            lensCol = mix(vec3(0.24, 0.34, 0.42), vec3(0.98, 0.78, 0.18), lv);
        } else if (uLensMode < 2.5) {
            lensCol = mix(vec3(0.85, 0.34, 0.26), vec3(0.18, 0.78, 0.42), lv);
        } else if (uLensMode < 3.5) {
            lensCol = mix(vec3(0.88, 0.46, 0.18), vec3(0.12, 0.78, 0.62), lv);
        } else if (uLensMode < 4.5) {
            lensCol = mix(vec3(0.32, 0.36, 0.42), vec3(0.22, 0.66, 0.96), lv);
        } else if (uLensMode < 5.5) {
            lensCol = mix(baseCol * 0.55, vColor.rgb, lv);
        } else if (uLensMode < 6.5) {
            lensCol = mix(vec3(0.20, 0.55, 0.78), vec3(0.96, 0.32, 0.18), lv);
        } else if (uLensMode < 7.5) {
            lensCol = mix(vec3(0.13, 0.18, 0.32), vec3(0.90, 0.82, 0.38), lv);
        } else {
            lensCol = mix(vec3(0.16, 0.52, 0.78), vec3(0.96, 0.59, 0.18), lv);
        }
        if (uLensAccessibility > 0.5 && uLensMode < 4.5) {
            lensCol = mix(vec3(0.16, 0.45, 0.73), vec3(0.92, 0.64, 0.22), lv);
        }
        float band = lv > 0.62 ? hatch * 0.14 : 0.0;
        if (uLensMode < 1.5) {
            band = hatch * smoothstep(0.22, 0.85, vMeta.w) * 0.27;
        } else if (uLensMode > 7.5 && uLensMode < 8.5) {
            float dryFront = smoothstep(0.15, 0.80, -vMeta.w);
            float moistTint = smoothstep(0.02, 0.35, vMeta.w);
            lensCol = mix(lensCol, vec3(0.27, 0.63, 0.77), moistTint * 0.22);
            lensCol = mix(lensCol, vec3(0.82, 0.35, 0.13), dryFront * 0.65);
            band = hatch * max(smoothstep(0.4, 0.78, vMeta.w), dryFront) * 0.20;
        }
        baseCol = mix(baseCol, lensCol, 0.62) + vec3(band);
    }
    if (uLensMode < 0.5) baseCol = mix(baseCol, vec3(0.24, 0.23, 0.21), clamp(vMeta.w, 0.0, 1.0) * 0.69);

    // Active Fire / Flood / Frost overlay
    float hazard = vMeta.y;
    vec3 emissive = vec3(0.0);
    if (hazard > 0.5) {
        if (hazard < 1.5) {
            float flick = 0.76 + 0.24 * sin(uTime * 10.0 + vWorldPos.x * 2.0);
            emissive = vec3(1.0, 0.38, 0.08) * flick * 0.82;
        } else if (hazard < 2.5) {
            baseCol = mix(baseCol, vec3(0.14, 0.52, 0.74), 0.55);
        } else if (hazard < 3.5) {
            baseCol = mix(baseCol, vec3(0.84, 0.94, 1.0), 0.62);
        } else {
            baseCol = mix(baseCol, vec3(0.30, 0.11, 0.06), 0.7);
            emissive = vec3(1.0, 0.29, 0.035) * (0.55 + nMid * 1.3);
        }
    }

    float ao = clamp(vColor.a, 0.62, 1.0);
    float ndotl = max(dot(microN, L), 0.0);
    float hemi = clamp(microN.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.52 + (1.0 - uDusk) * 0.12);
    float shadow = 1.0;
    if (ndotl > 0.02 && L.y > 0.02 && L.y < 0.94) {
        ivec2 hi = textureSize(uShadowHeights, 0) - ivec2(1);
        for (int stepIndex = 1; stepIndex <= 7; ++stepIndex) {
            float travel = float(stepIndex * stepIndex) * 0.48 + 0.9;
            vec3 ray = vWorldPos + L * travel;
            ivec2 cell = ivec2(floor(ray.xz + 0.5));
            if (any(lessThan(cell, ivec2(0))) || any(greaterThan(cell, hi))) break;
            float terrainHeight = texelFetch(uShadowHeights, cell, 0).r;
            shadow = min(shadow, 1.0 - smoothstep(0.18, 0.85, terrainHeight - ray.y) * 0.66);
        }
    }
    vec3 lit = baseCol * (ambient + uSunColor * ndotl * 0.94 * shadow) * ao;
    if (uLensMode > 0.5) lit = mix(lit, baseCol * 0.81, 0.30 + 0.38 * uDusk);

    // Fast squared-distance dusk lanterns (up to 6 nearest lanterns)
    if (uDusk > 0.10 && uLanternCount > 0) {
        float lanternPower = 0.0;
        for (int i = 0; i < 6; i++) {
            if (i >= uLanternCount) break;
            vec2 d = vWorldPos.xz - uLanterns[i].xz;
            float att = max(0.0, 1.0 - dot(d, d) * uLanterns[i].w);
            lanternPower += att * att;
        }
        vec3 warm = vec3(1.0, 0.66, 0.24) * min(lanternPower, 1.6) * uDusk;
        lit += baseCol * warm * 0.85 + warm * 0.14;
    }

    lit += vec3(0.65, 0.82, 1.0) * uLightning * 0.40 + emissive;

    float fogAmt = smoothstep(uPlanetR * 0.36, uPlanetR * 0.92, vCurvedDist) * 0.48;
    vec3 fogCol = mix(vec3(0.30, 0.66, 0.82), vec3(0.08, 0.15, 0.28), uDusk);
    fragColor = vec4(mix(lit, fogCol, fogAmt), 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 3. SILKY STYLIZED 3D OCEAN & RIVER WATER SHADER (Zero Polka Dots!)
    // -------------------------------------------------------------------------
    private const val WATER_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in float aDepth;

uniform mat4 uViewProj;
uniform vec2 uCamTarget;
uniform float uPlanetR;
uniform float uTime;

out vec3 vWorldPos;
out float vDepth;
out float vCurvedDist;

$PLANET_CURVE_GLSL

void main() {
    float wave = sin(aPos.x * 0.55 + aPos.z * 0.25 + uTime * 1.5) * 0.035;
    vec3 wp = vec3(aPos.x, aPos.y + wave * smoothstep(0.0, 0.35, aDepth), aPos.z);
    vec3 curved = applyPlanetCurve(wp, uCamTarget, uPlanetR);
    vWorldPos = wp;
    vDepth = aDepth;
    vCurvedDist = length(wp.xz - uCamTarget);
    gl_Position = uViewProj * vec4(curved, 1.0);
}
"""

    private const val WATER_FRAG = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in float vDepth;
in float vCurvedDist;

uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform float uDusk;
uniform float uTime;
uniform float uPlanetR;
uniform int uLanternCount;
uniform vec4 uLanterns[6];

out vec4 fragColor;

$FAST_NOISE_GLSL

void main() {
    if (vDepth < -0.10) discard;

    // Flowing organic dual-layer ripple noise (silky stylized water, zero polka dots!)
    vec2 uv1 = vWorldPos.xz * 0.52 + vec2(uTime * 0.24, uTime * 0.14);
    vec2 uv2 = vWorldPos.xz * 1.08 - vec2(uTime * 0.18, -uTime * 0.22);
    float n1 = vnoise(uv1);
    float n2 = vnoise(uv2);
    float ripple = (n1 - n2);

    vec3 N = normalize(vec3(ripple * 0.14, 1.0, (n1 + n2 - 1.0) * 0.10));

    // Luminous turquoise shallows -> rich sapphire mid -> deep indigo ocean
    vec3 shallow = mix(vec3(0.20, 0.76, 0.78), vec3(0.10, 0.36, 0.48), uDusk);
    vec3 mid     = mix(vec3(0.08, 0.48, 0.68), vec3(0.05, 0.20, 0.36), uDusk);
    vec3 deep    = mix(vec3(0.04, 0.26, 0.48), vec3(0.02, 0.10, 0.24), uDusk);

    float dMid  = smoothstep(0.04, 0.52, vDepth);
    float dDeep = smoothstep(0.45, 1.35, vDepth);
    vec3 waterCol = mix(mix(shallow, mid, dMid), deep, dDeep);

    // Subtle sunlit caustic shimmer in shallow water + gentle wave highlight streaks
    float caustic = smoothstep(0.62, 0.86, n1 * 0.55 + n2 * 0.45) * (1.0 - dDeep) * 0.16;
    waterCol += vec3(0.32, 0.88, 0.92) * caustic * (1.0 - uDusk * 0.6);

    // Soft animated coastal surf ribbon hugging beaches
    float surfWave = 0.045 * sin(uTime * 2.2 + vWorldPos.x * 0.7 + vWorldPos.z * 0.6);
    float shoreFoam = smoothstep(0.22 + surfWave, 0.02, vDepth) * smoothstep(-0.06, 0.02, vDepth);
    float foamBreak = smoothstep(0.30, 0.68, n2);
    waterCol = mix(waterCol, vec3(0.93, 0.98, 1.0), clamp(shoreFoam * (0.48 + 0.38 * foamBreak), 0.0, 0.82));

    // Crisp sun/moon specular glint
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 H = normalize(normalize(uSunDir) + V);
    float ndh = max(dot(N, H), 0.0);
    float s2 = ndh * ndh;
    float s4 = s2 * s2;
    float s8 = s4 * s4;
    float spec = s8 * s8;
    vec3 specCol = mix(vec3(1.0, 0.96, 0.84), vec3(0.70, 0.84, 1.0), uDusk);
    waterCol += specCol * spec * (0.58 - uDusk * 0.18);

    // Warm harbor lantern shimmer at dusk
    if (uDusk > 0.15 && uLanternCount > 0) {
        float refP = 0.0;
        for (int i = 0; i < 6; i++) {
            if (i >= uLanternCount) break;
            vec2 d = vWorldPos.xz - uLanterns[i].xz;
            float att = max(0.0, 1.0 - dot(d, d) * uLanterns[i].w);
            refP += att * att;
        }
        waterCol += vec3(1.0, 0.68, 0.24) * min(refP, 1.4) * (0.80 + 0.20 * ripple) * uDusk * 0.40;
    }

    float fogAmt = smoothstep(uPlanetR * 0.36, uPlanetR * 0.92, vCurvedDist) * 0.46;
    vec3 fogCol = mix(vec3(0.30, 0.66, 0.82), vec3(0.08, 0.15, 0.28), uDusk);
    waterCol = mix(waterCol, fogCol, fogAmt);

    float alpha = clamp(smoothstep(-0.04, 0.18, vDepth) * 0.86 + shoreFoam * 0.24, 0.0, 0.94);
    fragColor = vec4(waterCol, alpha);
}
"""

    // -------------------------------------------------------------------------
    // 4. INSTANCED 3D OBJECTS SHADER (Architectural Texture + Grounded Contact AO)
    // -------------------------------------------------------------------------
    private const val INSTANCED_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aColor;

layout(location = 3) in vec4 iPosScale;
layout(location = 4) in vec4 iRotTint;
layout(location = 5) in vec4 iExtra;

uniform mat4 uViewProj;
uniform vec2 uCamTarget;
uniform float uPlanetR;
uniform float uTime;

out vec3 vNormal;
out vec3 vColor;
out vec3 vLocalPos;
out float vEmissive;
out float vAlpha;
out float vCurvedDist;

$PLANET_CURVE_GLSL

void main() {
    float yaw = iRotTint.x;
    float cy = cos(yaw);
    float sy = sin(yaw);

    vec3 lp = aPos * iPosScale.w;
    float sway = iExtra.y;
    if (sway > 1.5) {
        float gesture = sin(uTime * (sway > 4.5 && sway < 5.5 ? 8.0 : 3.4) + iExtra.x);
        if (sway > 6.5) {
            lp.yz = vec2(lp.z * 0.24 + 0.085, lp.y - 0.37);
        } else if (sway > 5.5) {
            lp.x += gesture * 0.12 * step(0.48, aPos.y);
        } else if (sway > 3.5) {
            lp.z += (gesture * 0.17 + 0.13) * max(0.0, aPos.y);
            lp.y += abs(gesture) * 0.05;
        } else if (sway > 2.5) {
            lp.x += gesture * 0.065 * max(0.0, aPos.y);
            lp.z += 0.12 * max(0.0, aPos.y);
        } else {
            lp.z += abs(gesture) * 0.31 * max(0.0, aPos.y);
            lp.y -= abs(gesture) * 0.10 * max(0.0, aPos.y);
        }
    } else if (sway > 0.001) {
        float phase = iExtra.x + uTime * 2.2;
        lp.x += sin(phase) * sway * max(0.0, aPos.y);
        lp.z += cos(phase * 0.8) * sway * 0.55 * max(0.0, aPos.y);
    } else if (sway < -0.001) {
        float bob = abs(sin(uTime * 6.0 + iExtra.x)) * (-sway);
        lp.y += bob;
    }

    vec3 rotPos = vec3(lp.x * cy - lp.z * sy, lp.y, lp.x * sy + lp.z * cy);
    vec3 rotNrm = vec3(aNormal.x * cy - aNormal.z * sy, aNormal.y, aNormal.x * sy + aNormal.z * cy);

    vec3 worldPos = iPosScale.xyz + rotPos;
    vec3 curved = applyPlanetCurve(worldPos, uCamTarget, uPlanetR);

    vec3 col = aColor.rgb;
    float emissive = 0.0;
    if (aColor.a > 0.85) {
        emissive = iExtra.z;
        col = mix(col, vec3(1.0, 0.84, 0.42), clamp(emissive, 0.0, 1.0));
    } else if (aColor.a > 0.35) {
        col = mix(col, iRotTint.yzw, 0.82);
    } else if (iExtra.w < 0.92) {
        col = mix(col, iRotTint.yzw, 0.78);
        emissive = 0.45;
    }

    vNormal = normalize(rotNrm);
    vColor = col;
    vLocalPos = aPos;
    vEmissive = emissive;
    vAlpha = iExtra.w;
    vCurvedDist = length(worldPos.xz - uCamTarget);
    gl_Position = uViewProj * vec4(curved, 1.0);
}
"""

    private const val INSTANCED_FRAG = """#version 300 es
precision highp float;
in vec3 vNormal;
in vec3 vColor;
in vec3 vLocalPos;
in float vEmissive;
in float vAlpha;
in float vCurvedDist;

uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform float uDusk;
uniform float uPlanetR;
uniform float uLightning;

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    vec3 L = normalize(uSunDir);

    // Subtle handcrafted roof shingle / masonry surface grain
    float roofGrain = sin(vLocalPos.y * 22.0) * 0.032 + sin((vLocalPos.x + vLocalPos.z) * 16.0) * 0.022;
    vec3 texturedCol = vColor * (1.0 + roofGrain);

    // Soft grounded contact AO near model base so buildings & trees sit solidly on terrain
    float baseAo = mix(0.76, 1.0, smoothstep(-0.08, 0.48, vLocalPos.y));

    float ndotl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * 0.56;

    vec3 lit = texturedCol * (ambient + uSunColor * ndotl * 0.96) * baseAo;
    lit += vColor * vEmissive * 1.15;
    lit += vec3(0.65, 0.82, 1.0) * uLightning * 0.35;

    float fogAmt = smoothstep(uPlanetR * 0.38, uPlanetR * 0.92, vCurvedDist) * 0.44;
    vec3 fogCol = mix(vec3(0.30, 0.66, 0.82), vec3(0.08, 0.15, 0.28), uDusk);
    lit = mix(lit, fogCol, fogAmt);

    fragColor = vec4(lit, vAlpha);
}
"""

    // -------------------------------------------------------------------------
    // 5. 3D PARTICLE & VFX SHADER (Point Sprites on Curved Planet)
    // -------------------------------------------------------------------------
    private const val PARTICLE_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec4 aPosSize;
layout(location = 1) in vec4 aColor;

uniform mat4 uViewProj;
uniform vec2 uCamTarget;
uniform float uPlanetR;

out vec4 vColor;

$PLANET_CURVE_GLSL

void main() {
    vec3 curved = applyPlanetCurve(aPosSize.xyz, uCamTarget, uPlanetR);
    vec4 clip = uViewProj * vec4(curved, 1.0);
    vColor = aColor;
    gl_Position = clip;
    gl_PointSize = clamp(aPosSize.w * (28.0 / max(clip.w, 6.0)), 2.5, 52.0);
}
"""

    private const val PARTICLE_FRAG = """#version 300 es
precision highp float;
in vec4 vColor;
out vec4 fragColor;

void main() {
    vec2 p = gl_PointCoord - vec2(0.5);
    float r2 = dot(p, p);
    if (r2 > 0.25) discard;
    float soft = clamp(1.0 - r2 * 4.0, 0.0, 1.0);
    fragColor = vec4(vColor.rgb, vColor.a * soft);
}
"""

    fun buildSkyProgram(): Int = compileProgram(SKY_VERT, SKY_FRAG, "Sky")
    fun buildTerrainProgram(): Int = compileProgram(TERRAIN_VERT, TERRAIN_FRAG, "Terrain")
    fun buildWaterProgram(): Int = compileProgram(WATER_VERT, WATER_FRAG, "Water")
    fun buildInstancedProgram(): Int = compileProgram(INSTANCED_VERT, INSTANCED_FRAG, "Instanced")
    fun buildParticleProgram(): Int = compileProgram(PARTICLE_VERT, PARTICLE_FRAG, "Particle")

    private fun compileProgram(vertSrc: String, fragSrc: String, name: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc, "$name-VS")
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc, "$name-FS")
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link failed ($name): ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String, label: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile failed ($label): ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
