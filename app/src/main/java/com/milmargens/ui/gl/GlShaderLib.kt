package com.milmargens.ui.gl

import android.opengl.GLES30
import android.util.Log

/**
 * OpenGL ES 3.00 Shader Library for Mil Margens 3D Living Planet Engine.
 *
 * CRITICAL GLSL ES 3.00 RULE:
 * Every uniform shared between Vertex and Fragment shaders MUST have identical precision
 * qualifiers (highp in both VS and FS) so glLinkProgram succeeds on ALL GPUs & emulators.
 * Shaders are also optimized for lightweight ALU so mobile GPUs and emulators stay smooth.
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

    // -------------------------------------------------------------------------
    // 1. COSMIC SKY + ATMOSPHERIC GLOW SHADER (Lightweight Fullscreen Triangle)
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
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    float y = clamp(vUv.y, 0.0, 1.0);

    vec3 dayZenith   = vec3(0.04, 0.14, 0.28);
    vec3 dayHorizon  = vec3(0.24, 0.62, 0.80);
    vec3 duskZenith  = vec3(0.02, 0.04, 0.11);
    vec3 duskHorizon = vec3(0.14, 0.22, 0.38);

    if (uSeason > 2.5) {
        dayHorizon = mix(dayHorizon, vec3(0.45, 0.62, 0.70), 0.35);
    } else if (uSeason > 1.5) {
        dayHorizon = mix(dayHorizon, vec3(0.50, 0.72, 0.74), 0.22);
    }

    vec3 zenith = mix(dayZenith, duskZenith, uDusk);
    vec3 horizon = mix(dayHorizon, duskHorizon, uDusk);
    vec3 sky = mix(horizon, zenith, smoothstep(0.12, 0.86, y));

    // Soft turquoise atmospheric band (polynomial approximation instead of heavy exp)
    vec2 cOff = vec2((vUv.x - 0.5) * 1.15, vUv.y - 0.32);
    float radDiff = abs(length(cOff) - 0.42);
    float atmoBand = max(0.0, 1.0 - radDiff * 3.8);
    atmoBand = atmoBand * atmoBand * (0.45 + (1.0 - clamp(uZoom * 0.45, 0.0, 0.7)) * 0.40);
    sky += mix(vec3(0.32, 0.84, 0.96), vec3(0.24, 0.58, 0.92), uDusk) * atmoBand * 0.35;

    // Warm sun/dawn glow
    vec2 sOff = vUv - vec2(0.78, 0.76);
    float sunGlow = max(0.0, 1.0 - dot(sOff, sOff) * 5.2);
    sky += mix(vec3(1.0, 0.92, 0.72), vec3(1.0, 0.56, 0.26), uDusk) * (sunGlow * sunGlow) * (0.26 - uDusk * 0.08);

    // Crisp stars in upper cosmos only
    if (y > 0.38) {
        float starMask = smoothstep(0.38, 0.88, y) * (0.35 + uDusk * 0.65);
        vec2 scaled = vUv * vec2(96.0, 56.0);
        float h = hash21(floor(scaled));
        if (h > 0.980) {
            vec2 cell = fract(scaled) - 0.5;
            float d2 = dot(cell, cell);
            float star = max(0.0, 1.0 - d2 * 14.0) * starMask;
            sky += vec3(0.90, 0.96, 1.0) * star;
        }
    }

    sky += vec3(0.75, 0.88, 1.0) * uLightning * 0.32;
    fragColor = vec4(sky, 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 2. 3D CONTINUOUS TERRAIN SHADER (Dynamic Sun + 6 Lanterns + 7 Lenses)
    // -------------------------------------------------------------------------
    private const val TERRAIN_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aColor; // rgb = biome/border color, a = baked AO
layout(location = 3) in vec4 aMeta;  // x = lensValue (0..1), y = hazardCode, z = worldX, w = worldZ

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
uniform vec3 uSkyColor;
uniform vec3 uGroundColor;
uniform float uDusk;
uniform float uTime;
uniform float uLensMode;
uniform float uLightning;
uniform float uPlanetR;
uniform int uLanternCount;
uniform vec4 uLanterns[6]; // xyz = worldPos, w = invRadiusSq

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    vec3 L = normalize(uSunDir);

    vec3 baseCol = vColor.rgb;
    float ao = clamp(vColor.a, 0.58, 1.0);

    // Subtle macro painted texture without heavy trig
    float macro = sin(vWorldPos.x * 0.25 + vWorldPos.z * 0.21);
    baseCol *= (0.97 + 0.035 * macro);

    // Data Lens GPU Overlay (colorblind-safe tint + diagonal hatching)
    if (uLensMode > 0.5) {
        float lv = clamp(vMeta.x, 0.0, 1.0);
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
            lensCol = mix(baseCol * 0.7, vec3(0.96, 0.82, 0.26), lv);
        } else {
            lensCol = mix(vec3(0.20, 0.55, 0.78), vec3(0.96, 0.32, 0.18), lv);
        }
        float band = (lv > 0.62 && hatch > 0.5) ? 0.14 : 0.0;
        baseCol = mix(baseCol, lensCol, 0.62) + vec3(band);
    }

    // Active Fire / Flood / Frost overlay
    float hazard = vMeta.y;
    vec3 emissive = vec3(0.0);
    if (hazard > 0.5) {
        if (hazard < 1.5) {
            float flick = 0.76 + 0.24 * sin(uTime * 10.0 + vWorldPos.x * 2.0);
            emissive = vec3(1.0, 0.38, 0.08) * flick * 0.82;
        } else if (hazard < 2.5) {
            baseCol = mix(baseCol, vec3(0.14, 0.52, 0.74), 0.55);
        } else {
            baseCol = mix(baseCol, vec3(0.84, 0.94, 1.0), 0.62);
        }
    }

    float ndotl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * (0.50 + (1.0 - uDusk) * 0.12);
    vec3 lit = baseCol * (ambient + uSunColor * ndotl * 0.92) * ao;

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

    float fogAmt = smoothstep(uPlanetR * 0.34, uPlanetR * 0.88, vCurvedDist) * 0.52;
    vec3 fogCol = mix(vec3(0.24, 0.60, 0.78), vec3(0.07, 0.14, 0.26), uDusk);
    fragColor = vec4(mix(lit, fogCol, fogAmt), 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 3. ANIMATED 3D OCEAN & RIVER WATER SHADER (Fast Waves, Foam & Glint)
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
    float wave = sin(aPos.x * 0.75 + uTime * 1.9) * 0.045 + cos(aPos.z * 0.68 - uTime * 1.5) * 0.035;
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

void main() {
    if (vDepth < -0.15) discard;

    float w1 = sin(vWorldPos.x * 1.45 + uTime * 2.1 + vWorldPos.z * 0.55);
    float w2 = cos(vWorldPos.z * 1.65 - uTime * 1.8 - vWorldPos.x * 0.45);
    vec3 N = normalize(vec3(w1 * 0.11, 1.0, w2 * 0.11));

    vec3 shallow = mix(vec3(0.24, 0.76, 0.76), vec3(0.11, 0.36, 0.46), uDusk);
    vec3 mid     = mix(vec3(0.09, 0.46, 0.64), vec3(0.05, 0.19, 0.33), uDusk);
    vec3 deep    = mix(vec3(0.04, 0.24, 0.42), vec3(0.02, 0.09, 0.20), uDusk);

    float dMid = smoothstep(0.04, 0.55, vDepth);
    float dDeep = smoothstep(0.45, 1.40, vDepth);
    vec3 waterCol = mix(mix(shallow, mid, dMid), deep, dDeep);

    // Coastal white foam + gentle sunlit crests
    float foamWave = 0.05 * w1;
    float shoreFoam = smoothstep(0.25 + foamWave, 0.02, vDepth) * smoothstep(-0.10, 0.02, vDepth);
    float crestFoam = smoothstep(0.76, 0.96, (w1 + w2) * 0.5) * 0.16;
    waterCol = mix(waterCol, vec3(0.92, 0.98, 0.99), clamp(shoreFoam * 0.72 + crestFoam, 0.0, 0.82));

    // Fast specular sun/moon sparkle (4 squarings = ^16, much cheaper than pow(..., 42.0)!)
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 H = normalize(normalize(uSunDir) + V);
    float ndh = max(dot(N, H), 0.0);
    float s2 = ndh * ndh;
    float s4 = s2 * s2;
    float s8 = s4 * s4;
    float spec = s8 * s8;
    vec3 specCol = mix(vec3(1.0, 0.96, 0.82), vec3(0.68, 0.82, 1.0), uDusk);
    waterCol += specCol * spec * (0.65 - uDusk * 0.20);

    // Warm harbor lantern shimmer at dusk
    if (uDusk > 0.15 && uLanternCount > 0) {
        float refP = 0.0;
        for (int i = 0; i < 6; i++) {
            if (i >= uLanternCount) break;
            vec2 d = vWorldPos.xz - uLanterns[i].xz;
            float att = max(0.0, 1.0 - dot(d, d) * uLanterns[i].w);
            refP += att * att;
        }
        waterCol += vec3(1.0, 0.68, 0.24) * min(refP, 1.4) * (0.75 + 0.25 * w1) * uDusk * 0.42;
    }

    float fogAmt = smoothstep(uPlanetR * 0.34, uPlanetR * 0.88, vCurvedDist) * 0.50;
    vec3 fogCol = mix(vec3(0.24, 0.60, 0.78), vec3(0.07, 0.14, 0.26), uDusk);
    waterCol = mix(waterCol, fogCol, fogAmt);

    float alpha = clamp(smoothstep(-0.08, 0.18, vDepth) * 0.88 + shoreFoam * 0.22, 0.0, 0.93);
    fragColor = vec4(waterCol, alpha);
}
"""

    // -------------------------------------------------------------------------
    // 4. INSTANCED 3D OBJECTS SHADER (Buildings, Trees, Villagers, Boats, Squads)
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
    if (sway > 0.001) {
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

    float ndotl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * 0.55;

    vec3 lit = vColor * (ambient + uSunColor * ndotl * 0.95);
    lit += vColor * vEmissive * 1.15;
    lit += vec3(0.65, 0.82, 1.0) * uLightning * 0.35;

    float fogAmt = smoothstep(uPlanetR * 0.36, uPlanetR * 0.90, vCurvedDist) * 0.46;
    vec3 fogCol = mix(vec3(0.24, 0.60, 0.78), vec3(0.07, 0.14, 0.26), uDusk);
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
