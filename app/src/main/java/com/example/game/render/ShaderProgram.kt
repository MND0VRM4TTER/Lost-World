package com.example.game.render

import android.opengl.GLES20
import android.util.Log

class ShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val aColor: Int
    val aTexCoord: Int

    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uSunDir: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uTintColor: Int
    val uMaterialType: Int
    val uFlashPos: Int
    val uFlashColor: Int
    val uTime: Int
    val uWoundLevel: Int
    val uTexDiffuse: Int
    val uTexRock: Int
    val uTexSand: Int
    val uTexFoliage: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            val linkStatus = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                Log.e("ShaderProgram", "Link error: ${GLES20.glGetProgramInfoLog(prog)}")
            }
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uTintColor = GLES20.glGetUniformLocation(programId, "uTintColor")
        uMaterialType = GLES20.glGetUniformLocation(programId, "uMaterialType")
        uFlashPos = GLES20.glGetUniformLocation(programId, "uFlashPos")
        uFlashColor = GLES20.glGetUniformLocation(programId, "uFlashColor")
        uTime = GLES20.glGetUniformLocation(programId, "uTime")
        uWoundLevel = GLES20.glGetUniformLocation(programId, "uWoundLevel")
        uTexDiffuse = GLES20.glGetUniformLocation(programId, "uTexDiffuse")
        uTexRock = GLES20.glGetUniformLocation(programId, "uTexRock")
        uTexSand = GLES20.glGetUniformLocation(programId, "uTexSand")
        uTexFoliage = GLES20.glGetUniformLocation(programId, "uTexFoliage")
    }

    fun use() {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1i(uTexDiffuse, 0)
        GLES20.glUniform1i(uTexRock, 1)
        GLES20.glUniform1i(uTexSand, 2)
        GLES20.glUniform1i(uTexFoliage, 3)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e("ShaderProgram", "Compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        const val MAT_DEFAULT = 0f
        const val MAT_TERRAIN = 1f
        const val MAT_WOOD_CRATE = 2f
        const val MAT_CONCRETE = 3f
        const val MAT_METAL = 4f
        const val MAT_DINO_SKIN = 5f
        const val MAT_WATER = 6f
        const val MAT_EMISSIVE = 7f
        const val MAT_ARM_SKIN = 8f
        const val MAT_SKY = 9f
        const val MAT_TREE_BARK = 10f
        const val MAT_FOLIAGE = 11f
        const val MAT_SHADOW = 12f
        const val MAT_TEETH_HORN = 13f
        const val MAT_BLOOD_DECAL = 14f
        const val MAT_DINO_EYE = 15f

        private const val VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute vec2 aTexCoord;

            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform mediump float uMaterialType;
            uniform mediump float uTime;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec2 vTexCoord;

            void main() {
                vec3 localPos = aPosition;
                if (uMaterialType > 10.5 && uMaterialType < 11.5) {
                    // Subtle tropical wind sway on palm fronds & conifer tips
                    float tip = clamp(aTexCoord.y, 0.0, 1.0);
                    float phase = uTime * 1.6 + aPosition.x * 1.1 + aPosition.z * 0.9;
                    localPos.x += sin(phase) * 0.045 * tip;
                    localPos.y += cos(phase * 0.85) * 0.022 * tip;
                }
                vec4 worldPos = uModelMatrix * vec4(localPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * vec4(localPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec2 vTexCoord;

            uniform sampler2D uTexDiffuse;
            uniform sampler2D uTexRock;
            uniform sampler2D uTexSand;
            uniform sampler2D uTexFoliage;

            uniform vec3 uSunDir;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uTintColor;
            uniform mediump float uMaterialType;
            uniform vec3 uFlashPos;
            uniform vec3 uFlashColor;
            uniform mediump float uTime;
            uniform mediump float uWoundLevel;

            vec3 acesFilmic(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 toCam = uCameraPos - vWorldPos;
                float distSq = dot(toCam, toCam);
                float invDist = inversesqrt(max(distSq, 0.0001));
                vec3 V = toCam * invDist;
                vec3 L = normalize(uSunDir);

                // 12. Soft Feathered Contact Shadow Decal
                if (uMaterialType > 11.5 && uMaterialType < 12.5) {
                    vec2 d = (vTexCoord - vec2(0.5, 0.5)) * 2.0;
                    float r2 = dot(d, d);
                    float alpha = clamp((1.0 - r2) * (1.0 - r2) * 0.58, 0.0, 0.58);
                    float fogFade = clamp(1.0 - exp(-(distSq * uFogDensity * uFogDensity) * 1.4), 0.0, 1.0);
                    gl_FragColor = vec4(vColor * uTintColor, alpha * (1.0 - fogFade));
                    return;
                }

                // 14. Arterial Wet Blood Splatters & Pools on Terrain
                if (uMaterialType > 13.5 && uMaterialType < 14.5) {
                    vec2 d = (vTexCoord - vec2(0.5, 0.5)) * 2.0;
                    vec4 pattern = texture2D(uTexRock, vTexCoord * 1.6);
                    float r = sqrt(dot(d, d)) + (pattern.a - 0.5) * 0.42;
                    float mask = 1.0 - smoothstep(0.45, 0.92, r);
                    float fogFade = clamp(1.0 - exp(-(distSq * uFogDensity * uFogDensity) * 1.6), 0.0, 1.0);
                    vec3 H = normalize(L + V);
                    float wetSpec = pow(max(dot(vec3(0.0, 1.0, 0.0), H), 0.0), 42.0) * 0.55;
                    vec3 bloodCol = vec3(0.24, 0.015, 0.012) * (0.65 + 0.55 * pattern.a) + vec3(0.95, 0.85, 0.80) * wetSpec;
                    bloodCol = mix(bloodCol, uFogColor, fogFade);
                    gl_FragColor = vec4(bloodCol, mask * 0.92 * (1.0 - fogFade));
                    return;
                }

                // 9. Atmospheric Rayleigh/Mie Sky Dome + Crisp Coastal Clouds
                if (uMaterialType > 8.5 && uMaterialType < 9.5) {
                    vec3 viewDir = normalize(vWorldPos - uCameraPos);
                    float elev = clamp(viewDir.y, 0.0, 1.0);
                    vec3 horizonCol = mix(uFogColor, vec3(0.74, 0.90, 0.98), 0.56);
                    vec3 zenithCol = mix(uFogColor * 0.48, vec3(0.14, 0.46, 0.85), 0.88);
                    vec3 skyCol = mix(horizonCol, zenithCol, pow(elev, 0.50));

                    if (viewDir.y > 0.02) {
                        vec2 cloudUv = viewDir.xz / (viewDir.y + 0.18) * 0.34 + vec2(uTime * 0.008, uTime * 0.004);
                        float cTex1 = texture2D(uTexSand, cloudUv).a;
                        float cTex2 = texture2D(uTexRock, cloudUv * 1.9 - vec2(uTime * 0.01, 0.0)).a;
                        float cloudDensity = smoothstep(0.52, 0.84, cTex1 * 0.62 + cTex2 * 0.38);
                        float horizonFade = smoothstep(0.02, 0.24, viewDir.y);
                        float sunSide = 0.72 + 0.28 * max(dot(viewDir, L), 0.0);
                        vec3 cloudCol = mix(vec3(0.86, 0.90, 0.95), vec3(1.04, 1.02, 0.98), sunSide);
                        skyCol = mix(skyCol, cloudCol, cloudDensity * horizonFade * 0.58);
                    }

                    float sunAmt = max(dot(viewDir, L), 0.0);
                    float s2 = sunAmt * sunAmt;
                    float s8 = s2 * s2 * s2 * s2;
                    float s64 = s8 * s8 * s8 * s8;
                    float s256 = s64 * s64 * s64 * s64;
                    skyCol += vec3(0.32, 0.26, 0.14) * s8 + vec3(0.70, 0.64, 0.46) * s64 + vec3(1.22, 1.12, 0.92) * s256;
                    gl_FragColor = vec4(acesFilmic(skyCol), 1.0);
                    return;
                }

                // 7. Pure Emissive (Eyes, LEDs, Tritium Sights, Muzzle Tracers)
                if (uMaterialType > 6.5 && uMaterialType < 7.5) {
                    gl_FragColor = vec4(vColor * uTintColor, 1.0);
                    return;
                }

                vec3 baseColor = vColor * uTintColor;
                float roughness = 0.68;
                float metallic = 0.0;
                float specScale = 0.22;
                float wrapLighting = 0.0;
                float backTranslucency = 0.0;

                if (uMaterialType > 0.5 && uMaterialType < 1.5) {
                    // 1. MAT_TERRAIN: Pre-baked jungle soil + volcanic wet/dry sand + cliff rock with 2-axis bump relief
                    vec2 uv = vWorldPos.xz * 0.16;
                    vec4 gTex = texture2D(uTexDiffuse, uv);
                    vec4 gTexR = texture2D(uTexDiffuse, uv + vec2(0.008, 0.0));
                    vec4 gTexU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.008));

                    vec4 rTex = texture2D(uTexRock, (vWorldPos.xy + vWorldPos.zy) * 0.14);
                    vec4 sTex = texture2D(uTexSand, uv * 1.15);

                    float slope = 1.0 - clamp(N.y, 0.0, 1.0);
                    float rockMix = smoothstep(0.14, 0.38, slope);
                    float sandMix = 1.0 - smoothstep(0.65, 1.75, vWorldPos.y);
                    float wetness = 1.0 - smoothstep(0.05, 0.95, vWorldPos.y);

                    vec3 floraCol = baseColor * gTex.rgb * 1.38;
                    vec3 sandCol = baseColor * sTex.rgb * 1.20 * mix(1.0, 0.58, wetness);
                    vec3 groundCol = mix(floraCol, sandCol, sandMix);
                    vec3 cliffCol = rTex.rgb * mix(vec3(0.95, 0.92, 0.88), vec3(0.45, 0.55, 0.36), clamp(N.y * 0.7, 0.0, 0.35));
                    baseColor = mix(groundCol, cliffCol, rockMix);

                    float bx = (gTexR.g - gTex.g) * 1.55;
                    float bz = (gTexU.g - gTex.g) * 1.55;
                    N = normalize(N + vec3(-bx, 0.0, -bz) * (0.85 + rockMix * 0.75));
                    roughness = mix(0.84, 0.24, wetness);
                    specScale = mix(0.08, 0.52, wetness);

                } else if (uMaterialType > 1.5 && uMaterialType < 2.5) {
                    // 2. MAT_WOOD_CRATE: Weathered walnut / crate timber grain + dual-axis plank bump
                    vec2 uv = vTexCoord * 1.3;
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tR = texture2D(uTexDiffuse, uv + vec2(0.01, 0.0));
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.01));
                    baseColor = baseColor * t.rgb * 1.48;
                    N = normalize(N + vec3((tR.g - t.g) * 1.35, (tU.g - t.g) * 1.15, 0.0));
                    roughness = 0.58;
                    specScale = 0.24;

                } else if (uMaterialType > 2.5 && uMaterialType < 3.5) {
                    // 3. MAT_CONCRETE / BOULDERS: Weathered reinforced concrete / basalt strata + moss top
                    vec2 uv = vWorldPos.xy * 0.24 + vWorldPos.zy * 0.24;
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tR = texture2D(uTexDiffuse, uv + vec2(0.012, 0.0));
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.012));
                    float mossMask = smoothstep(0.60, 0.92, N.y) * smoothstep(0.28, 0.65, t.g);
                    vec3 stoneCol = baseColor * t.rgb * 1.44;
                    baseColor = mix(stoneCol, vec3(0.16, 0.28, 0.12), mossMask * 0.52);
                    N = normalize(N + vec3(-(tR.g - t.g) * 1.45, (tU.g - t.g) * 0.45, -(tU.g - t.g) * 1.10));
                    roughness = 0.72;
                    specScale = 0.22;

                } else if (uMaterialType > 3.5 && uMaterialType < 4.5) {
                    // 4. MAT_METAL: Cook-Torrance brushed gunmetal / brushed stainless steel / anodized frame
                    vec2 uv = vTexCoord * 2.2;
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tR = texture2D(uTexDiffuse, uv + vec2(0.009, 0.0));
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.009));
                    N = normalize(N + vec3((tR.g - t.g) * 0.75, (tU.g - t.g) * 0.55, 0.0));
                    float edgeWear = 1.0 - abs(dot(N, V));
                    baseColor = baseColor * t.rgb * 1.24 + vec3(0.05, 0.06, 0.07) * (edgeWear * edgeWear);
                    metallic = 0.72;
                    roughness = 0.28;
                    specScale = 0.96;

                } else if (uMaterialType > 4.5 && uMaterialType < 5.5) {
                    // 5. MAT_DINO_SKIN: Clean 1:1 tiger stripes, countershading & reptilian scale relief
                    vec2 uv = vTexCoord;
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tR = texture2D(uTexDiffuse, uv + vec2(0.005, 0.0));
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.005));

                    float luma = dot(t.rgb, vec3(0.30, 0.59, 0.11));
                    float lumaR = dot(tR.rgb, vec3(0.30, 0.59, 0.11));
                    float lumaU = dot(tU.rgb, vec3(0.30, 0.59, 0.11));
                    baseColor = baseColor * t.rgb * 1.38;
                    N = normalize(N + vec3((lumaR - luma) * 2.4, (lumaU - luma) * 2.4, 0.0));

                    float bloodMask = 0.0;
                    if (uWoundLevel > 0.04) {
                        vec4 wTex = texture2D(uTexRock, vTexCoord * 1.4);
                        bloodMask = smoothstep(0.84 - uWoundLevel * 0.65, 0.95 - uWoundLevel * 0.35, wTex.g);
                        baseColor = mix(baseColor, vec3(0.28, 0.012, 0.012), bloodMask * 0.92);
                    }

                    roughness = mix(0.44 - 0.10 * luma, 0.16, bloodMask);
                    specScale = mix(0.36, 0.95, bloodMask);
                    wrapLighting = 0.28;

                } else if (uMaterialType > 14.5 && uMaterialType < 15.5) {
                    // 15. MAT_DINO_EYE: Wet reptilian iris & slit pupil with crisp specular highlight
                    wrapLighting = 0.14;
                    roughness = 0.10;
                    specScale = 1.45;

                } else if (uMaterialType > 5.5 && uMaterialType < 6.5) {
                    // 6. MAT_WATER: Multi-layer animated ocean swells + Fresnel reflection + shore foam
                    vec2 wUv1 = vWorldPos.xz * 0.065 + vec2(uTime * 0.028, uTime * 0.016);
                    vec2 wUv2 = vWorldPos.xz * 0.145 - vec2(uTime * 0.022, -uTime * 0.032);
                    vec4 w1 = texture2D(uTexSand, wUv1);
                    vec4 w2 = texture2D(uTexRock, wUv2);
                    float waveH = (w1.a + w2.a) * 0.5;
                    N = normalize(vec3((w1.a - 0.5) * 0.45 + (w2.a - 0.5) * 0.32, 1.0, (w2.a - 0.5) * 0.42));

                    float NdotV = max(dot(N, V), 0.02);
                    float oneMinusNV = 1.0 - NdotV;
                    float nv2 = oneMinusNV * oneMinusNV;
                    float fresnel = 0.06 + 0.94 * (nv2 * nv2);

                    vec3 deepWater = vec3(0.02, 0.18, 0.25);
                    vec3 shallowTeal = vec3(0.08, 0.45, 0.44);
                    vec3 waterBody = mix(deepWater, shallowTeal, waveH);
                    vec3 skyReflect = mix(uFogColor * 0.95, vec3(0.54, 0.78, 0.92), 0.58);
                    baseColor = mix(waterBody, skyReflect, fresnel * 0.80);

                    float foam = smoothstep(0.68, 0.86, waveH);
                    baseColor = mix(baseColor, vec3(0.86, 0.91, 0.91), foam * 0.38);

                    roughness = 0.16;
                    specScale = 1.15;

                } else if (uMaterialType > 7.5 && uMaterialType < 8.5) {
                    // 8. MAT_ARM_SKIN: Smooth sun-tanned human skin + subtle subsurface warmth
                    vec2 uv = vTexCoord * 2.2;
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tR = texture2D(uTexDiffuse, uv + vec2(0.01, 0.0));
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.01));
                    baseColor = baseColor * t.rgb * 1.12;
                    N = normalize(N + vec3((tR.g - t.g) * 0.65, (tU.g - t.g) * 0.65, 0.0));

                    float wound = 0.0;
                    if (uWoundLevel > 0.05) {
                        vec4 wTex = texture2D(uTexRock, vTexCoord * 2.2);
                        wound = smoothstep(0.83 - uWoundLevel * 0.58, 0.94 - uWoundLevel * 0.32, wTex.g);
                        baseColor = mix(baseColor, vec3(0.32, 0.015, 0.015), wound * 0.86);
                    }
                    wrapLighting = 0.36;
                    roughness = mix(0.56, 0.22, wound);
                    specScale = mix(0.22, 0.72, wound);

                } else if (uMaterialType > 9.5 && uMaterialType < 10.5) {
                    // 10. MAT_TREE_BARK: Deep fibrous redwood & palm bark ridges
                    vec2 uv = vec2(vTexCoord.x * 2.0, vTexCoord.y * 1.4);
                    vec4 t = texture2D(uTexDiffuse, uv);
                    vec4 tU = texture2D(uTexDiffuse, uv + vec2(0.0, 0.015));
                    baseColor = baseColor * t.rgb * 1.42;
                    N = normalize(N + vec3(0.0, (tU.g - t.g) * 1.5, 0.0));
                    roughness = 0.88;
                    specScale = 0.06;

                } else if (uMaterialType > 10.5 && uMaterialType < 11.5) {
                    // 11. MAT_FOLIAGE: Alpha-cutout serrated palm/fern leaflets & redwood conifer boughs
                    vec4 t = texture2D(uTexDiffuse, vTexCoord);
                    if (t.a < 0.38) discard;
                    if (!gl_FrontFacing) N = -N;
                    baseColor = baseColor * t.rgb * 1.44;
                    wrapLighting = 0.34;
                    backTranslucency = 0.56;
                    roughness = 0.48;
                    specScale = 0.22;

                } else if (uMaterialType > 12.5 && uMaterialType < 13.5) {
                    // 13. MAT_TEETH_HORN: Enamel ivory fangs, claws & Stego/Trike horns
                    vec4 t = texture2D(uTexSand, vTexCoord * 2.0);
                    baseColor *= (0.90 + t.a * 0.16);
                    roughness = 0.28;
                    specScale = 0.58;
                }

                // Physically-based Hemisphere + Sun + Cook-Torrance GGX Specular + Schlick Fresnel
                float rawNdotL = dot(N, L);
                float NdotL = max(rawNdotL, 0.0);
                float NdotV = max(dot(N, V), 0.04);
                float wrapDiff = max((rawNdotL + wrapLighting) / (1.0 + wrapLighting), 0.0);
                float hemi = N.y * 0.5 + 0.5;

                vec3 skyAmb = mix(vec3(0.20, 0.25, 0.22), uFogColor * 0.68, 0.36);
                vec3 groundBounce = vec3(0.12, 0.12, 0.08);
                vec3 ambient = mix(groundBounce, skyAmb, hemi);

                vec3 sunCol = vec3(1.28, 1.12, 0.90);
                vec3 diffCol = baseColor * (1.0 - metallic * 0.62);
                vec3 litColor = diffCol * (ambient + sunCol * mix(NdotL, wrapDiff, step(0.01, wrapLighting)));

                // Subsurface warm scattering on human skin & foliage silhouettes
                if (wrapLighting > 0.28 && metallic < 0.1) {
                    float sssMask = pow(clamp(1.0 - abs(rawNdotL), 0.0, 1.0), 2.0) * (1.0 - NdotV * 0.5);
                    vec3 sssTint = (uMaterialType > 7.5 && uMaterialType < 8.5)
                        ? vec3(0.55, 0.16, 0.09)
                        : vec3(0.32, 0.42, 0.14);
                    litColor += baseColor * sssTint * (sssMask * 0.38);
                }

                // Mobile Cook-Torrance GGX Microfacet Specular (safe mediump alpha floor)
                vec3 H = normalize(L + V);
                float NdotH = max(dot(N, H), 0.0);
                float HdotV = max(dot(H, V), 0.0);
                if (NdotH > 0.001) {
                    float a = clamp(roughness * roughness, 0.04, 1.0);
                    float a2 = a * a;
                    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
                    float D = a2 / (3.14159 * denom * denom + 0.0005);
                    vec3 F0 = mix(vec3(0.04), baseColor, metallic);
                    float omhv = 1.0 - HdotV;
                    float om2 = omhv * omhv;
                    vec3 F = F0 + (1.0 - F0) * (om2 * om2 * omhv);
                    float vis = 0.25 / max(NdotL * 0.4 + NdotV * 0.6, 0.15);
                    vec3 spec = D * F * vis * specScale * (0.35 + 0.65 * NdotL);
                    litColor += min(spec, vec3(2.2)) * sunCol;
                }

                if (backTranslucency > 0.01) {
                    float bl = max(dot(-V, L), 0.0);
                    float backLight = bl * bl * bl;
                    litColor += baseColor * vec3(0.68, 0.88, 0.30) * (backLight * backTranslucency);
                }

                // Dynamic Muzzle / Explosion Point Light
                if (dot(uFlashColor, uFlashColor) > 0.001) {
                    vec3 flashDir = uFlashPos - vWorldPos;
                    float flashDistSq = dot(flashDir, flashDir) + 0.35;
                    float flashDiff = max(dot(N, normalize(flashDir)), 0.25);
                    litColor += baseColor * (uFlashColor * (flashDiff / flashDistSq) * 8.5);
                }

                // Subtle Fresnel Grazing Rim & Sky IBL Reflection
                float rimBase = 1.0 - NdotV;
                float rim3 = rimBase * rimBase * rimBase;
                litColor += mix(vec3(0.36, 0.44, 0.36), uFogColor, 0.5) * (rim3 * (0.12 + metallic * 0.44));

                // ACES Filmic Tone Mapping
                litColor = acesFilmic(litColor);

                // Aerial Perspective starting cleanly beyond 42m so mid-range dinos & trees stay sharp!
                float dist = sqrt(distSq);
                float fogDist = max(dist - 42.0, 0.0);
                float fogCoord = (fogDist * fogDist * uFogDensity * uFogDensity) * 1.12;
                float fogFactor = clamp(1.0 - exp(-fogCoord), 0.0, 0.68);
                float sunScatter = pow(max(dot(-V, L), 0.0), 4.0) * 0.16;
                vec3 finalFog = mix(uFogColor, vec3(0.95, 0.88, 0.72), sunScatter);
                vec3 finalColor = mix(litColor, finalFog, fogFactor);

                gl_FragColor = vec4(finalColor, 1.0);
            }
        """
    }
}
