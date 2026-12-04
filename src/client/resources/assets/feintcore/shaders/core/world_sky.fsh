#version 330

// The title screen's world backgrounds: the sky, drawn first over the whole screen. Screen is the size in pixels and
// the glow's centre; Moon is the moon's centre and size in pixels.
layout(std140) uniform WorldConfig {
    mat4 SceneProj;
    vec4 Info;
    vec4 Land;
    vec4 Screen;
    vec4 Moon;
    vec4 Lights[11];
};

in vec2 texCoord;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p), u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}
float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { v += a * noise(p); p = p * 2.03 + 7.1; a *= 0.5; }
    return v;
}

void main() {
    vec2 res = Screen.xy;
    vec2 fc = texCoord * res;
    float time = Info.y;
    vec2 uv = fc / res.y;
    float r = length(uv - Screen.zw / res.y);
    float edge = length((fc / res - 0.5) * vec2(res.x / res.y, 1.0));
    vec3 col;
    if (Info.x > 1.5) {
        // the End: deep indigo overhead, violet and brighter toward the horizon, a drifting haze and square stars
        float y = fc.y / res.y;
        float horizon = Screen.w / res.y - 0.12;
        float up = clamp((y - horizon) / (1.0 - horizon), 0.0, 1.0);
        col = mix(vec3(0.43, 0.29, 0.64), vec3(0.2, 0.13, 0.32), smoothstep(0.0, 0.45, up));
        col = mix(col, vec3(0.09, 0.065, 0.15), smoothstep(0.3, 1.0, up));
        col += vec3(0.5, 0.3, 0.72) * (exp(-r * r * 5.0) * 0.22 + exp(-r * 2.0) * 0.06);
        col += vec3(0.32, 0.2, 0.46) * (fbm(uv * 2.2 + vec2(time * 0.008, 0.0)) - 0.5) * 0.18 * (1.0 - up);
        col *= 1.0 - 0.35 * smoothstep(0.7, 1.7, edge);
        float px = max(1.0, res.y / 900.0);
        vec2 cell = floor(fc / (46.0 * px));
        vec3 rs = fract(sin(vec3(dot(cell, vec2(127.1, 311.7)), dot(cell, vec2(269.5, 183.3)), dot(cell, vec2(419.2, 371.9)))) * 43758.5453);
        vec2 spot = (cell + 0.12 + rs.xy * 0.76) * 46.0 * px;
        float big = rs.z > 0.93 ? 3.0 : rs.z > 0.7 ? 2.0 : 1.0;
        vec2 off = abs(fc - spot);
        float inStar = step(max(off.x, off.y), big * px * 0.5 + 0.25) * step(0.42, rs.x * 0.5 + rs.z * 0.5);
        float twinkle = 0.6 + 0.4 * sin(time * (0.8 + rs.y * 2.2) + rs.x * 40.0);
        col = mix(col, vec3(1.0, 0.97, 1.0), inStar * twinkle * (0.5 + 0.5 * rs.y) * smoothstep(0.05, 0.35, up));
        col += (hash(fc + fract(time * 7.0) * 311.0) - 0.5) * 0.012;
    } else if (Info.x > 0.5) {
        // the Nether: no sky, a thick blood-red haze brightest low down where the lava glows, with smoky drifts
        float y = fc.y / res.y;
        col = mix(vec3(0.42, 0.075, 0.045), vec3(0.11, 0.018, 0.015), smoothstep(0.25, 1.0, y));
        col += vec3(0.55, 0.14, 0.05) * (exp(-r * r * 6.0) * 0.28 + exp(-r * 2.2) * 0.05);
        col *= 0.78 + fbm(uv * 1.7 + vec2(time * 0.015, time * 0.006)) * 0.5;
        col *= 1.0 - 0.4 * smoothstep(0.6, 1.6, edge);
        col += (hash(fc + fract(time * 7.0) * 311.0) - 0.5) * 0.014;
    } else {
        // the Overworld at night: a dark haze, a glow behind the crest, the aurora and a square moon
        float n = fbm(uv * 1.4 + vec2(time * 0.01, -time * 0.006));
        float v = 0.012 + smoothstep(0.45, 1.0, n) * 0.07;
        v += exp(-r * r * 9.0) * 0.16 + exp(-r * 2.4) * 0.035;
        vec2 m = (fc - Moon.xy) / Moon.z;
        float d = length(m);
        v *= 1.0 - smoothstep(0.6, 1.6, edge);
        col = vec3(v) + vec3(0.80, 0.87, 1.0) * (exp(-d * 1.6) * 0.07 + exp(-d * 0.5) * 0.02);
        float glow = 0.0;
        for (int k = 0; k < 3; k++) {
            float fk = float(k);
            float line = 0.74 + fk * 0.08 + (fbm(vec2(uv.x * (0.9 + fk * 0.3) + time * (0.02 + fk * 0.008), fk * 3.1)) - 0.5) * 0.35;
            float above = uv.y - line;
            float curtain = smoothstep(-0.015, 0.0, above) * exp(-max(above, 0.0) * (9.0 - fk * 2.0));
            float rays = 0.35 + 0.65 * pow(noise(vec2(uv.x * 46.0 + fk * 11.0 + time * 0.4, time * 0.2 + fk)), 1.6);
            glow += curtain * rays * (0.55 - fk * 0.12);
        }
        vec3 tint = mix(vec3(0.18, 0.95, 0.62), vec3(0.55, 0.35, 1.0), smoothstep(0.74, 1.05, uv.y));
        col += tint * glow * 0.24 * (1.0 - smoothstep(0.75, 1.5, edge));
        // the moon: a square face of pale pixels with darker patches, and a soft glow round it
        if (max(abs(m.x), abs(m.y)) < 0.5) {
            vec2 cellM = floor((m + 0.5) * 8.0);
            float patch = hash(cellM + 3.0) > 0.72 ? 0.78 : 1.0;
            col += vec3(0.86, 0.88, 0.92) * patch;
        }
        col += vec3(0.6, 0.66, 0.8) * exp(-max(max(abs(m.x), abs(m.y)) - 0.5, 0.0) * 9.0) * 0.12;
        col += (hash(fc + fract(time * 7.0) * 311.0) - 0.5) * 0.016;
    }
    fragColor = vec4(max(col, 0.0) * (1.0 - Info.w), 1.0);
}
