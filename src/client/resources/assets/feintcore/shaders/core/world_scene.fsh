#version 330

// Info: x the world (0 Overworld, 1 Nether, 2 the End), y seconds, z the lava's frame, w how far the scene is dimmed.
// A face's colour carries its light (r), its block texture's cell in the atlas (g) and how it is drawn (b):
// 0 solid, 1 solid without the End's crystal light (bedrock), 2 cut out (leaves, iron bars), 3 glowing, 4 lava,
// 5 an end crystal's core, 6 its glass, 7 the ender dragon. Kinds 5 to 7 sample the atlas directly at faceUv.
uniform sampler2D AtlasSampler;

layout(std140) uniform WorldConfig {
    mat4 SceneProj;
    vec4 Info;
    vec4 Land;
    vec4 Screen;
    vec4 Moon;
    vec4 Lights[11];
};

in vec2 faceUv;
in vec4 faceInfo;
in vec3 worldPos;
in float fogAmount;

out vec4 fragColor;

const vec2 ATLAS = vec2(1024.0, 384.0);

// one level of a block texture: level L keeps cells of 32 >> L pixels, each a tile of 16 >> L with its edges wrapped
// round it, in rows that start 128 - 128 >> L down the atlas
vec4 cellLevel(float cell, vec2 uv, float level) {
    float scale = exp2(-level);
    float size = 32.0 * scale;
    vec2 corner = vec2(mod(cell, 32.0), floor(cell / 32.0)) * size + vec2(0.0, 128.0 - 128.0 * scale);
    vec2 px = corner + 8.0 * scale + floor(clamp(uv, 0.0, 0.999) * 16.0 * scale);
    return texture(AtlasSampler, (px + 0.5) / ATLAS);
}

// nearest pixels up close, blended mip levels further away, as the game draws blocks
vec4 block(float cell, vec2 uv) {
    vec2 dx = dFdx(uv * 16.0);
    vec2 dy = dFdy(uv * 16.0);
    float lod = clamp(0.5 * log2(max(max(dot(dx, dx), dot(dy, dy)), 1e-6)), 0.0, 3.0);
    float low = floor(lod);
    vec4 a = cellLevel(cell, uv, low);
    if (lod - low < 0.01) {
        return a;
    }
    return mix(a, cellLevel(cell, uv, min(low + 1.0, 3.0)), lod - low);
}

void main() {
    float light = faceInfo.r * 1.25;
    float cell = floor(faceInfo.g * 255.0 + 0.5);
    float kind = floor(faceInfo.b * 255.0 + 0.5);
    float world = Info.x;
    vec4 t = kind > 4.5 ? texture(AtlasSampler, faceUv) : block(kind > 3.5 ? cell + Info.z : cell, faceUv);
    vec3 col;
    if (world > 1.5) {
        // the End
        vec3 c = t.rgb * vec3(1.0, 0.96, 1.0);
        float glow = 0.0;
        if (kind > 6.5) {
            if (t.a < 0.5) discard;
            c = t.rgb * 1.35;
            if (t.r > 0.6 && t.b > 0.6 && t.g < 0.45) glow = 1.0;
        } else if (kind > 5.5) {
            if (t.a < 0.5) discard;
            glow = 1.0;
            c = t.rgb;
        } else if (kind > 4.5) {
            glow = 1.0;
            c = t.rgb;
        } else if (kind > 1.5 && kind < 2.5) {
            if (t.a < 0.5) discard;
        }
        vec3 lit = c * light * 0.82;
        // the crystals light the pillar tops pink, and the exit portal throws a warm glow round the middle
        if (kind < 0.5) {
            for (int k = 0; k < 11; k++) {
                vec3 d = worldPos - Lights[k].xyz;
                vec3 tint = k == 10 ? vec3(1.0, 0.86, 0.6) : vec3(0.95, 0.45, 1.0);
                lit += c * tint * Lights[k].w * exp(-min(dot(d, d), 4000.0) * 0.02);
            }
        }
        if (glow > 0.5) lit = c * 1.15;
        col = mix(vec3(0.3, 0.19, 0.44), lit, pow(clamp(fogAmount, 0.0, 1.0), 0.55));
    } else if (world > 0.5) {
        // the Nether: lit dim and warm, glowing orange near the lava river; shroomlight, glowstone and lava shine
        float glow = kind > 2.5 && kind < 4.5 ? 1.0 : 0.0;
        float heat = exp(-abs(worldPos.x) / 8.0) * exp(-max(worldPos.y + 1.0, 0.0) / 3.0);
        vec3 lit = t.rgb * (light * 1.1 * vec3(1.0, 0.9, 0.86) + vec3(1.0, 0.42, 0.12) * heat * 0.9);
        lit = mix(lit, t.rgb * 1.2, glow);
        float fog = pow(clamp(fogAmount * 1.3, 0.0, 1.0), 0.6);
        col = mix(vec3(0.32, 0.055, 0.04), lit, mix(fog, max(fog, 0.6), glow));
    } else {
        // a moonlit night: dimmer and a touch cooler, but the block colours stay true
        if (kind > 1.5 && kind < 2.5 && t.a < 0.5) discard;
        vec3 c = mix(vec3(dot(t.rgb, vec3(0.3, 0.55, 0.15))), t.rgb, 0.9) * vec3(0.94, 0.97, 1.04);
        col = c * light * fogAmount;
    }
    fragColor = vec4(col * (1.0 - Info.w), 1.0);
}
