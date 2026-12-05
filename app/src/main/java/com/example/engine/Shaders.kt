package com.example.engine

object Shaders {

    const val SHADOW_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
uniform mat4 uLightSpaceMatrix;
uniform mat4 uModel;
void main() {
    gl_Position = uLightSpaceMatrix * uModel * vec4(aPos, 1.0);
}
"""

    const val SHADOW_INSTANCED_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 4) in vec4 aInstCol0;
layout(location = 5) in vec4 aInstCol1;
layout(location = 6) in vec4 aInstCol2;
layout(location = 7) in vec4 aInstCol3;
uniform mat4 uLightSpaceMatrix;
void main() {
    mat4 instModel = mat4(aInstCol0, aInstCol1, aInstCol2, aInstCol3);
    gl_Position = uLightSpaceMatrix * instModel * vec4(aPos, 1.0);
}
"""

    const val SHADOW_FRAG = """#version 300 es
precision mediump float;
void main() {
}
"""

    const val PBR_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec3 aTangent;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightSpaceMatrix;
uniform vec4 uColorTint;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec3 vTangent;
out vec4 vFragPosLightSpace;
out vec4 vInstTint;

void main() {
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    vWorldPos = worldPos.xyz;
    mat3 normalMat = transpose(inverse(mat3(uModel)));
    vNormal = normalize(normalMat * aNormal);
    vTangent = normalize(normalMat * aTangent);
    vUv = aUv;
    vFragPosLightSpace = uLightSpaceMatrix * worldPos;
    vInstTint = uColorTint;
    gl_Position = uViewProj * worldPos;
}
"""

    const val PBR_INSTANCED_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec3 aTangent;
layout(location = 4) in vec4 aInstCol0;
layout(location = 5) in vec4 aInstCol1;
layout(location = 6) in vec4 aInstCol2;
layout(location = 7) in vec4 aInstCol3;
layout(location = 8) in vec4 aInstColor;

uniform mat4 uViewProj;
uniform mat4 uLightSpaceMatrix;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out vec3 vTangent;
out vec4 vFragPosLightSpace;
out vec4 vInstTint;

void main() {
    mat4 instModel = mat4(aInstCol0, aInstCol1, aInstCol2, aInstCol3);
    vec4 worldPos = instModel * vec4(aPos, 1.0);
    vWorldPos = worldPos.xyz;
    mat3 normalMat = mat3(instModel);
    vNormal = normalize(normalMat * aNormal);
    vTangent = normalize(normalMat * aTangent);
    vUv = aUv;
    vFragPosLightSpace = uLightSpaceMatrix * worldPos;
    vInstTint = aInstColor;
    gl_Position = uViewProj * worldPos;
}
"""

    const val PBR_FRAG = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in vec3 vTangent;
in vec4 vFragPosLightSpace;
in vec4 vInstTint;

layout(location = 0) out vec4 FragColor;
layout(location = 1) out vec4 BrightColor;

uniform vec3 uCameraPos;
uniform vec3 uAlbedo;
uniform float uMetallic;
uniform float uRoughness;
uniform vec3 uEmissive;
uniform float uEmissiveStrength;
uniform int uMaterialMode; // 0=Standard, 1=Track, 2=Crystal/Energy, 3=Terrain, 4=Hologram/Shield
uniform float uTime;

uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uAmbientSky;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform vec3 uSkyHorizon;
uniform vec3 uSkyTop;

uniform sampler2D uShadowMap;
uniform sampler2D uAlbedoMap;
uniform sampler2D uNormalMap;
uniform int uHasAlbedoMap;
uniform int uHasNormalMap;
uniform int uShadowsEnabled;
uniform int uReflectionsEnabled;
uniform int uVolumetricEnabled;

uniform int uNumPointLights;
uniform vec3 uLightPos[8];
uniform vec3 uLightColor[8];
uniform float uLightIntensity[8];

const float PI = 3.14159265359;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise2d(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float DistributionGGX(vec3 N, vec3 H, float roughness) {
    float a = roughness * roughness;
    float a2 = a * a;
    float NdotH = max(dot(N, H), 0.0);
    float NdotH2 = NdotH * NdotH;
    float denom = (NdotH2 * (a2 - 1.0) + 1.0);
    denom = PI * denom * denom;
    return a2 / max(denom, 0.0001);
}

float GeometrySchlickGGX(float NdotV, float roughness) {
    float r = roughness + 1.0;
    float k = (r * r) / 8.0;
    return NdotV / max(NdotV * (1.0 - k) + k, 0.0001);
}

float GeometrySmith(vec3 N, vec3 V, vec3 L, float roughness) {
    return GeometrySchlickGGX(max(dot(N, V), 0.0), roughness) *
           GeometrySchlickGGX(max(dot(N, L), 0.0), roughness);
}

vec3 FresnelSchlick(float cosTheta, vec3 F0) {
    return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

float CalcShadow(vec4 fragPosLightSpace, vec3 N, vec3 L) {
    if (uShadowsEnabled == 0) return 0.0;
    vec3 projCoords = fragPosLightSpace.xyz / max(fragPosLightSpace.w, 0.0001);
    projCoords = projCoords * 0.5 + 0.5;
    if (projCoords.z > 1.0 || projCoords.x < 0.0 || projCoords.x > 1.0 || projCoords.y < 0.0 || projCoords.y > 1.0) {
        return 0.0;
    }
    float bias = max(0.004 * (1.0 - dot(N, L)), 0.0012);
    vec2 texelSize = 1.0 / vec2(textureSize(uShadowMap, 0));
    float shadow = 0.0;
    for (int x = -1; x <= 1; ++x) {
        for (int y = -1; y <= 1; ++y) {
            float pcfDepth = texture(uShadowMap, projCoords.xy + vec2(x, y) * texelSize).r;
            shadow += (projCoords.z - bias > pcfDepth) ? 1.0 : 0.0;
        }
    }
    return shadow / 9.0;
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 T = normalize(vTangent - dot(vTangent, N) * N);
    vec3 B = cross(N, T);
    mat3 TBN = mat3(T, B, N);

    // Procedural tangent-space micro-normal & surface detail or GLB normal map
    vec2 detailUv = vWorldPos.xz * 0.45 + vUv * 2.0;
    float n0 = noise2d(detailUv * 3.0);
    float nx = noise2d(detailUv * 3.0 + vec2(0.08, 0.0)) - n0;
    float nz = noise2d(detailUv * 3.0 + vec2(0.0, 0.08)) - n0;
    vec3 tangentBump = normalize(vec3(-nx * 1.6, -nz * 1.6, 1.0));
    if (uHasNormalMap == 1) {
        vec3 mapN = texture(uNormalMap, vUv).xyz * 2.0 - 1.0;
        N = normalize(TBN * mapN);
    } else if (uMaterialMode == 1 || uMaterialMode == 3) {
        N = normalize(TBN * tangentBump);
    }

    vec3 baseAlbedo = uAlbedo * vInstTint.rgb;
    if (uHasAlbedoMap == 1) {
        baseAlbedo *= texture(uAlbedoMap, vUv).rgb;
    }
    float metallic = clamp(uMetallic, 0.0, 1.0);
    float roughness = clamp(uRoughness, 0.06, 0.96);
    vec3 emissive = uEmissive * uEmissiveStrength;

    if (uMaterialMode == 1) {
        // 3D Spline Track surface with luminous lane guides, chevron boost strips & metallic panels
        float trackLocalX = (vUv.x - 0.5) * 11.2;
        float trackLocalS = vUv.y * 120.0;
        float laneLine = 0.0;
        for (int i = -2; i <= 2; i++) {
            float lx = float(i) * 1.6;
            float distLine = abs(trackLocalX - lx);
            laneLine += smoothstep(0.06, 0.012, distLine) * 0.28;
        }
        float outerRail = smoothstep(0.28, 0.02, abs(abs(trackLocalX) - 4.35));
        float panelGrid = smoothstep(0.92, 0.99, sin(trackLocalS * 1.4)) * 0.36;
        float chevron = smoothstep(0.75, 0.96, sin((trackLocalS + abs(trackLocalX) * 0.6) * 0.7 - uTime * 3.8));
        baseAlbedo *= (0.86 + 0.24 * n0);
        emissive += (uEmissive * (outerRail * 1.65 + laneLine * 0.62 + panelGrid * 0.42 + chevron * 0.16));
        roughness = mix(roughness, 0.16, clamp(outerRail + laneLine * 0.5, 0.0, 1.0));
    } else if (uMaterialMode == 3) {
        // Contoured Terrain with strata bands & rock shading
        float strata = 0.8 + 0.3 * sin(vWorldPos.y * 1.7 + n0 * 2.5);
        baseAlbedo *= strata * (0.85 + 0.3 * n0);
    } else if (uMaterialMode == 2) {
        // Crystal / Energy core pulse
        float pulse = 0.75 + 0.35 * sin(uTime * 5.0 + vWorldPos.y * 2.0 + vWorldPos.z * 0.4);
        emissive *= pulse;
    } else if (uMaterialMode == 4) {
        // Shield / Hologram fresnel grid
        float scan = 0.5 + 0.5 * sin(vWorldPos.y * 18.0 - uTime * 10.0);
        emissive += baseAlbedo * scan * 0.8;
    }

    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 F0 = mix(vec3(0.04), baseAlbedo, metallic);

    // Directional Sun/Moon Light + Shadow
    vec3 L = normalize(uSunDir);
    vec3 H = normalize(V + L);
    float NdotL = max(dot(N, L), 0.0);
    float shadow = CalcShadow(vFragPosLightSpace, N, L);

    float NDF = DistributionGGX(N, H, roughness);
    float G = GeometrySmith(N, V, L, roughness);
    vec3 F = FresnelSchlick(max(dot(H, V), 0.0), F0);
    vec3 kS = F;
    vec3 kD = (vec3(1.0) - kS) * (1.0 - metallic);
    vec3 spec = (NDF * G * F) / max(4.0 * max(dot(N, V), 0.0) * NdotL + 0.001, 0.001);
    vec3 Lo = (1.0 - shadow) * ((kD * baseAlbedo / PI + spec) * uSunColor * NdotL);

    // Dynamic Point Lights (lasers, explosions, crystals, muzzle flashes)
    for (int i = 0; i < uNumPointLights; i++) {
        vec3 pVec = uLightPos[i] - vWorldPos;
        float distSq = dot(pVec, pVec);
        float atten = uLightIntensity[i] / (1.0 + 0.12 * distSq + 0.02 * distSq * distSq);
        if (atten > 0.01) {
            vec3 pL = normalize(pVec);
            vec3 pH = normalize(V + pL);
            float pNdotL = max(dot(N, pL), 0.0);
            float pNDF = DistributionGGX(N, pH, roughness);
            float pG = GeometrySmith(N, V, pL, roughness);
            vec3 pF = FresnelSchlick(max(dot(pH, V), 0.0), F0);
            vec3 pSpec = (pNDF * pG * pF) / max(4.0 * max(dot(N, V), 0.0) * pNdotL + 0.001, 0.001);
            vec3 pKd = (vec3(1.0) - pF) * (1.0 - metallic);
            Lo += (pKd * baseAlbedo / PI + pSpec) * uLightColor[i] * atten * pNdotL;
        }
    }

    // Hemisphere Ambient + Screen-Space Sky Reflection Approximation
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uAmbientSky * 0.24, uAmbientSky * 0.74, hemi) * baseAlbedo;

    if (uReflectionsEnabled == 1) {
        vec3 R = reflect(-V, N);
        float rH = clamp(R.y * 0.5 + 0.5, 0.0, 1.0);
        vec3 envColor = mix(uSkyHorizon, uSkyTop, rH);
        vec3 Fenv = FresnelSchlick(max(dot(N, V), 0.0), F0);
        ambient += envColor * Fenv * (1.0 - roughness) * (0.45 + 0.55 * metallic);
    }

    // Cinematic Rim Glow
    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2);
    vec3 rimLight = uSkyHorizon * rim * 0.20;

    vec3 color = ambient + Lo + emissive + rimLight;

    // Volumetric Height + Distance Fog Approximation
    float viewDist = length(uCameraPos - vWorldPos);
    float heightFactor = exp(-max(vWorldPos.y + 1.5, 0.0) * 0.16);
    float fogAmount = 1.0 - exp(-viewDist * uFogDensity * (0.65 + 0.55 * heightFactor));
    if (uVolumetricEnabled == 1) {
        float sunScatter = pow(max(dot(normalize(vWorldPos - uCameraPos), L), 0.0), 6.0);
        vec3 volFogColor = mix(uFogColor * 0.74, uSunColor * 0.62, sunScatter * 0.28);
        color = mix(color, volFogColor, clamp(fogAmount * 0.88, 0.0, 0.72));
    } else {
        color = mix(color, uFogColor, clamp(fogAmount * 0.68, 0.0, 0.62));
    }

    float alpha = (uMaterialMode == 4) ? vInstTint.a : 1.0;
    FragColor = vec4(color, alpha);

    // Bright pass extraction for multi-pass HDR Bloom
    float brightness = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 bright = (brightness > 1.15) ? color * min((brightness - 1.15) * 1.10, 1.65) : vec3(0.0);
    bright += emissive * 0.42;
    BrightColor = vec4(bright, 1.0);
}
"""

    const val SKY_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
uniform mat4 uViewProjNoTrans;
out vec3 vDir;
void main() {
    vDir = aPos;
    vec4 pos = uViewProjNoTrans * vec4(aPos, 1.0);
    gl_Position = pos.xyww;
}
"""

    const val SKY_FRAG = """#version 300 es
precision highp float;
in vec3 vDir;
layout(location = 0) out vec4 FragColor;
layout(location = 1) out vec4 BrightColor;

uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uAccentGlow;
uniform float uTime;
uniform float uNightFactor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

void main() {
    vec3 dir = normalize(vDir);
    float h = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
    float horizonPow = pow(1.0 - clamp(abs(dir.y), 0.0, 1.0), 4.0);
    vec3 sky = mix(uSkyHorizon, uSkyTop, pow(clamp(dir.y, 0.0, 1.0), 0.62));
    sky += uAccentGlow * horizonPow * 0.38;

    // Animated Aurora / Nebula ribbons in upper sky
    float ribbon = sin(dir.x * 5.0 + uTime * 0.5 + sin(dir.z * 3.0 + uTime * 0.3)) * 0.5 + 0.5;
    float auroraMask = smoothstep(0.08, 0.65, dir.y) * smoothstep(0.95, 0.35, dir.y);
    sky += uAccentGlow * pow(ribbon, 3.0) * auroraMask * (0.28 + 0.45 * uNightFactor);

    // Stars at night / cosmic sky
    if (dir.y > 0.02) {
        vec2 starUv = floor((dir.xz / (dir.y + 0.35)) * 90.0);
        float s = hash(starUv);
        if (s > 0.991) {
            float twinkle = 0.6 + 0.4 * sin(uTime * 4.0 + s * 100.0);
            sky += vec3(0.9, 0.95, 1.0) * twinkle * (0.35 + 0.85 * uNightFactor);
        }
    }

    // Sun / Portal Core Disc & Corona
    float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
    float sunDisc = smoothstep(0.9965, 0.9992, sunDot);
    float sunHalo = pow(sunDot, 22.0) * 0.72 + pow(sunDot, 4.0) * 0.16;
    vec3 sunContrib = uSunColor * (sunDisc * 3.4 + sunHalo);
    sky += sunContrib;

    FragColor = vec4(sky, 1.0);
    BrightColor = vec4(sunContrib * 0.62 + uAccentGlow * pow(ribbon, 3.0) * auroraMask * 0.34, 1.0);
}
"""

    const val PARTICLE_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos; // quad corner -0.5..0.5
layout(location = 4) in vec4 aInstPosScale; // xyz = world pos, w = size
layout(location = 5) in vec4 aInstColor; // rgba

uniform mat4 uViewProj;
uniform vec3 uCamRight;
uniform vec3 uCamUp;

out vec2 vQuadUv;
out vec4 vColor;

void main() {
    vQuadUv = aPos.xy + 0.5;
    vColor = aInstColor;
    vec3 worldPos = aInstPosScale.xyz
        + uCamRight * (aPos.x * aInstPosScale.w)
        + uCamUp * (aPos.y * aInstPosScale.w);
    gl_Position = uViewProj * vec4(worldPos, 1.0);
}
"""

    const val PARTICLE_FRAG = """#version 300 es
precision mediump float;
in vec2 vQuadUv;
in vec4 vColor;
layout(location = 0) out vec4 FragColor;
layout(location = 1) out vec4 BrightColor;

void main() {
    vec2 p = vQuadUv * 2.0 - 1.0;
    float d = length(p);
    if (d > 1.0) discard;
    float core = exp(-d * d * 7.5);
    float halo = pow(1.0 - d, 2.2);
    vec3 col = mix(vColor.rgb, vec3(1.0), core * 0.72);
    float alpha = (core * 0.9 + halo * 0.6) * vColor.a;
    FragColor = vec4(col * alpha, alpha);
    BrightColor = vec4(col * alpha * 1.15, alpha);
}
"""

    const val QUAD_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos.xy, 0.0, 1.0);
}
"""

    const val BLUR_FRAG = """#version 300 es
precision mediump float;
in vec2 vUv;
out vec4 FragColor;

uniform sampler2D uImage;
uniform vec2 uDirection;

void main() {
    vec2 texOffset = 1.0 / vec2(textureSize(uImage, 0));
    float weights[5] = float[](0.227027, 0.1945946, 0.1216216, 0.054054, 0.016216);
    vec3 result = texture(uImage, vUv).rgb * weights[0];
    for (int i = 1; i < 5; i++) {
        vec2 off = uDirection * texOffset * float(i) * 1.35;
        result += texture(uImage, vUv + off).rgb * weights[i];
        result += texture(uImage, vUv - off).rgb * weights[i];
    }
    FragColor = vec4(result, 1.0);
}
"""

    const val COMPOSITE_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 FragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uBloomTex;
uniform vec2 uSunScreenPos;
uniform vec3 uSunColor;
uniform float uSunVisible;
uniform int uBloomEnabled;
uniform int uGodRaysEnabled;
uniform int uMotionBlurEnabled;
uniform int uDofEnabled;
uniform float uSpeedFactor;
uniform float uHitFlash;
uniform float uExposure;

vec3 ACESFilm(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec2 uv = vUv;
    vec3 hdr = texture(uSceneTex, uv).rgb;

    // Subtle radial Motion Blur / Speed Lines at high velocity
    if (uMotionBlurEnabled == 1 && uSpeedFactor > 0.05) {
        vec2 centerVec = uv - vec2(0.5, 0.45);
        float edge = clamp(length(centerVec) * 1.4, 0.0, 1.0);
        vec2 blurStep = centerVec * (0.010 * uSpeedFactor * edge);
        vec3 mb = hdr;
        mb += texture(uSceneTex, uv - blurStep).rgb;
        mb += texture(uSceneTex, uv - blurStep * 2.0).rgb;
        mb += texture(uSceneTex, uv - blurStep * 3.0).rgb;
        hdr = mix(hdr, mb * 0.25, 0.55 * edge);
    }

    // Subtle peripheral Depth of Field softening
    if (uDofEnabled == 1) {
        float distC = length(uv - vec2(0.5, 0.52));
        float dofMask = smoothstep(0.32, 0.72, distC);
        if (dofMask > 0.01) {
            vec2 px = 1.6 / vec2(textureSize(uSceneTex, 0));
            vec3 soft = (
                texture(uSceneTex, uv + vec2(px.x, 0.0)).rgb +
                texture(uSceneTex, uv - vec2(px.x, 0.0)).rgb +
                texture(uSceneTex, uv + vec2(0.0, px.y)).rgb +
                texture(uSceneTex, uv - vec2(0.0, px.y)).rgb
            ) * 0.25;
            hdr = mix(hdr, soft, dofMask * 0.42);
        }
    }

    // Multi-pass HDR Bloom
    if (uBloomEnabled == 1) {
        vec3 bloom = texture(uBloomTex, uv).rgb;
        hdr += bloom * 0.32;
    }

    // Screen-Space God Rays / Light Shafts + Lens Flare
    if (uGodRaysEnabled == 1 && uSunVisible > 0.01) {
        vec2 delta = (uv - uSunScreenPos) * (1.0 / 16.0) * 0.65;
        vec2 sampleUv = uv;
        float illumDecay = 1.0;
        vec3 shafts = vec3(0.0);
        for (int i = 0; i < 16; i++) {
            sampleUv -= delta;
            vec3 s = texture(uBloomTex, clamp(sampleUv, 0.0, 1.0)).rgb;
            shafts += s * illumDecay * 0.065;
            illumDecay *= 0.92;
        }
        float sunDist = length(uv - uSunScreenPos);
        float flareGhost = smoothstep(0.18, 0.0, length(uv - (vec2(1.0) - uSunScreenPos))) * 0.22;
        hdr += (shafts * 0.38 + uSunColor * flareGhost * 0.72) * uSunVisible * smoothstep(1.3, 0.0, sunDist);
    }

    // ACES Filmic Tone Mapping + Color Grading
    vec3 mapped = ACESFilm(hdr * uExposure);
    mapped = pow(mapped, vec3(1.0 / 2.15));

    // Cinematic Vignette + Damage Red Pulse
    float vig = smoothstep(0.95, 0.35, length(uv - 0.5));
    mapped *= mix(0.74, 1.03, vig);
    if (uHitFlash > 0.01) {
        float edgeRed = smoothstep(0.25, 0.78, length(uv - 0.5));
        mapped = mix(mapped, vec3(1.0, 0.12, 0.18), uHitFlash * edgeRed * 0.68);
    }

    FragColor = vec4(mapped, 1.0);
}
"""
}
