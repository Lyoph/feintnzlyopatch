#version 330

#moj_import <feintcore:feint_logo.glsl>

// The "Feint logo" and "Yin yang" title backdrops, drawn whole in 3D, back to front:
//   void     near-black space with a faint drifting haze and a soft glow behind the centrepiece
//   stars    round stars on layers of depth, drifting slowly toward the viewer, so near ones pass faster (parallax)
//   comets   a few shooting stars at a time, far off, each a bright head with a tapering tail
//   hero     the centrepiece: the Feint mark (white, like the website's) inside two tilted rings of dots, or a glossy
//            yin-yang coin that drifts, can be thrown, and tilts as it moves
// Pixels are measured from the top left, y down. The hero has its own eye straight in front of it, so it is never seen
// skewed wherever it sits on the screen.
layout(std140) uniform SpaceConfig {
    mat4 HeroRot;  // view-space directions into the hero's own space
    vec4 Screen;   // width, height (pixels), time (s), dim (0 to 1)
    vec4 Look;     // camera lean x, y (-1 to 1), hover (0 to 1), mode (0 the logo, 1 the yin-yang, -1 none)
    vec4 Hero;     // centre x, y (pixels), size (pixels: the logo's square, or the coin's diameter), glow boost
    vec4 Motion;   // hero velocity x, y (pixels/s), ring clock (s), hero alpha
    vec4 Shape;    // the logo's shape, see feint_logo.glsl
};

uniform sampler2D SdfSampler;

in vec2 texCoord;

out vec4 fragColor;

const float PI = 3.14159265;
const float CAMERA = 340.0;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec4 hash43(vec3 p) {
    vec4 p4 = fract(vec4(p.xyzx) * vec4(0.1031, 0.1030, 0.0973, 0.1099));
    p4 += dot(p4, p4.wzxy + 33.33);
    return fract((p4.xxyz + p4.yzzw) * p4.zywx);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = p - i;
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1, 0)), u.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + 7.1;
        a *= 0.5;
    }
    return v;
}

// ---------------------------------------------------------------------------------------------------------- stars

vec3 stars(vec3 rd, float focal, float time) {
    const float RANGE = 640.0;
    const float NEAR = 150.0;
    const float SPEED = 10.0;
    const float CELL = 24.0;
    const int LAYERS = 8;
    vec3 acc = vec3(0.0);
    for (int k = 0; k < LAYERS; k++) {
        float travel = time * SPEED + float(k) * RANGE / float(LAYERS);
        float cycle = floor(travel / RANGE);
        float d = RANGE - (travel - cycle * RANGE) + NEAR;
        vec2 q = rd.xy / rd.z * d;
        vec2 cell = floor(q / CELL);
        vec4 h = hash43(vec3(cell, float(k) * 17.0 + cycle * 131.0));
        if (h.w > 0.62) {
            continue;
        }
        vec2 sp = (cell + 0.2 + 0.6 * h.xy) * CELL;
        float fp = d / (focal * rd.z);
        float r = mix(0.06, 0.42, pow(h.z, 4.0));
        float dist = length(q - sp);
        float rr = max(r, fp * 0.75);
        float energy = (r * r) / (rr * rr);
        float disc = 1.0 - smoothstep(rr - fp * 0.5, rr + fp * 0.5, dist);
        float halo = exp(-dist / (rr * 2.5)) * 0.22;
        float fade = (1.0 - smoothstep(RANGE * 0.7 + NEAR, RANGE + NEAR, d)) * smoothstep(NEAR, NEAR + 70.0, d);
        float twinkle = 0.72 + 0.28 * sin(time * (0.8 + h.x * 2.4) + h.y * 40.0);
        vec3 tint = mix(vec3(0.72, 0.82, 1.0), vec3(1.0, 0.93, 0.84), fract(h.x * 13.1 + h.z * 3.7));
        tint = mix(vec3(1.0), tint, 0.55);
        acc += tint * (disc + halo) * energy * fade * twinkle * 1.15;
    }
    return acc;
}

// --------------------------------------------------------------------------------------------------------- comets

// A point in the backdrop's space (y down, z away) on the screen, in pixels.
vec2 project(vec3 p, vec2 centre, float focal) {
    return centre + p.xy / p.z * focal;
}

float segment(vec2 p, vec2 a, vec2 b, out float s) {
    vec2 ab = b - a;
    s = clamp(dot(p - a, ab) / max(dot(ab, ab), 1e-4), 0.0, 1.0);
    return length(p - a - ab * s);
}

vec3 comets(vec2 pix, vec2 centre, float focal, float time) {
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 4; i++) {
        float period = 5.5 + float(i) * 2.3;
        float tt = time + float(i) * 3.7;
        float n = floor(tt / period);
        float life = 1.9;
        float u = tt - n * period;
        if (u > life) {
            continue;
        }
        vec4 h = hash43(vec3(float(i) * 7.0, n, 3.0));
        vec4 g = hash43(vec3(n, float(i) * 5.0, 11.0));
        float z = mix(380.0, 900.0, h.x);
        // starts somewhere across the upper part of the screen, heading down and to one side
        vec2 startPx = vec2(mix(0.05, 0.95, h.y) * Screen.x, mix(-0.05, 0.45, h.z) * Screen.y);
        float side = g.x < 0.5 ? -1.0 : 1.0;
        float ang = mix(0.35, 0.95, g.y);
        vec2 dirPx = vec2(cos(ang) * side, sin(ang));
        float speedPx = mix(0.45, 0.85, g.z) * Screen.y;
        vec3 s0 = vec3((startPx - centre) / focal * z, z);
        vec3 vel = vec3(dirPx * speedPx / focal * z, -z * 0.10);
        float tail = 0.42;
        vec2 head = project(s0 + vel * u, centre, focal);
        vec2 back = project(s0 + vel * max(u - tail, -0.08), centre, focal);
        float s;
        float dist = segment(pix, back, head, s);
        float scale = 520.0 / z;
        float width = mix(0.35, 1.3, s) * scale + 0.35;
        float fade = smoothstep(0.0, 0.18, u) * (1.0 - smoothstep(life - 0.55, life, u));
        float core = exp(-pow(dist / width, 2.0)) * pow(s, 1.6);
        float dh = length(pix - head);
        float headGlow = exp(-pow(dh / (2.2 * scale + 0.6), 2.0)) * 1.3 + exp(-dh / (10.0 * scale)) * 0.18;
        vec3 tint = mix(vec3(0.55, 0.72, 1.0), vec3(1.0), s);
        acc += (tint * core + vec3(1.0) * headGlow) * fade * mix(0.55, 1.0, g.w);
    }
    return acc;
}

// ------------------------------------------------------------------------------------------------------ the rings

// One tilted ring of dots round the logo, with a brighter dot running round it, in the hero's view space (the rings
// keep still while the logo turns). Returns the light it adds; hidden where the logo is nearer.
vec3 ring(vec3 ro, vec3 rd, float radius, float tilt, float speed, float phase, float footprint, bool hit, float tHit,
        float clock) {
    // the ring lies flat (in x and z), leaned a little toward the viewer, then turned in the screen's plane
    const float lean = 0.305;
    float c = cos(tilt);
    float sn = sin(tilt);
    vec3 n0 = vec3(0.0, cos(lean), -sin(lean));
    vec3 nrm = vec3(n0.x * c - n0.y * sn, n0.x * sn + n0.y * c, n0.z);
    float denom = dot(rd, nrm);
    if (abs(denom) < 1e-4) {
        return vec3(0.0);
    }
    float t = -dot(ro, nrm) / denom;
    if (t <= 0.0 || (hit && tHit < t)) {
        return vec3(0.0);
    }
    vec3 p = ro + rd * t;
    vec3 ax = vec3(c, sn, 0.0);
    vec3 aw = normalize(cross(nrm, ax));
    vec2 q = vec2(dot(p, ax), dot(p, aw));
    float fp = footprint * t;
    if (abs(length(q) - radius) > fp * 8.0 + 4.0) {
        return vec3(0.0);
    }
    const float DOTS = 120.0;
    float gap = 2.0 * PI / DOTS;
    float th = atan(q.y, q.x);
    float thd = (floor(th / gap) + 0.5) * gap;
    vec2 dotQ = vec2(cos(thd), sin(thd)) * radius;
    // dots on the near half (toward the viewer, -z) are brighter
    float front = 1.0 - smoothstep(-4.0, 4.0, (ax * dotQ.x + aw * dotQ.y).z);
    float dotR = max(0.32, fp * 0.8);
    float dd = length(q - dotQ);
    float a = (1.0 - smoothstep(dotR - fp * 0.5, dotR + fp * 0.5, dd)) * mix(0.13, 0.30, front);
    // a faint line joining the dots
    a += exp(-pow((length(q) - radius) / (fp * 0.8), 2.0)) * mix(0.025, 0.05, front);
    // the runner
    float at = clock * speed + phase;
    vec2 runQ = vec2(cos(at), sin(at)) * radius;
    float runFront = mix(0.55, 1.0, 1.0 - smoothstep(-4.0, 4.0, (ax * runQ.x + aw * runQ.y).z));
    float dr = length(q - runQ) / fp;
    a += (exp(-pow(dr / 1.8, 2.0)) * 0.85 + exp(-dr / 5.0) * 0.16) * runFront;
    return vec3(a);
}

// ----------------------------------------------------------------------------------------------------- the coin

const float COIN_R = 60.0;
const float COIN_T = 5.0;
const float COIN_B = 2.2;

float coinMap(vec3 p) {
    vec2 w = vec2(length(p.xy) - (COIN_R - COIN_B), abs(p.z) - (COIN_T - COIN_B));
    return min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - COIN_B;
}

vec3 coinNormal(vec3 p) {
    const vec2 k = vec2(1.0, -1.0);
    const float h = 0.02;
    return normalize(k.xyy * coinMap(p + k.xyy * h) + k.yyx * coinMap(p + k.yyx * h) + k.yxy * coinMap(p + k.yxy * h)
            + k.xxx * coinMap(p + k.xxx * h));
}

// 1 white, 0 black, on a disc of radius 1 (y down); e is the edge softness.
float yinYang(vec2 u, float e) {
    float top = length(u - vec2(0.0, -0.5));
    float bottom = length(u - vec2(0.0, 0.5));
    float c = smoothstep(-e, e, -u.x);
    c = mix(c, 1.0, 1.0 - smoothstep(0.5 - e, 0.5 + e, top));
    c = mix(c, 0.0, 1.0 - smoothstep(0.5 - e, 0.5 + e, bottom));
    c = mix(c, 0.0, 1.0 - smoothstep(0.14 - e, 0.14 + e, top));
    c = mix(c, 1.0, 1.0 - smoothstep(0.14 - e, 0.14 + e, bottom));
    return c;
}

vec3 coinShade(vec3 p, vec3 no, vec3 n, vec3 rdView, float e) {
    vec3 v = -rdView;
    float rim = smoothstep(COIN_R - COIN_B * 1.6, COIN_R - COIN_B * 0.6, length(p.xy));
    vec2 u = p.xy / (COIN_R - COIN_B * 1.6);
    if (p.z > 0.0) {
        u.x = -u.x; // the back shows the same face, mirrored
    }
    float w = yinYang(u, e);
    vec3 albedo = mix(vec3(0.045, 0.048, 0.06), vec3(0.94, 0.945, 0.96), w);
    albedo = mix(albedo, vec3(0.78, 0.80, 0.86), rim);
    float wrap = 0.5 + 0.5 * dot(n, FEINT_KEY);
    float fill = max(dot(n, FEINT_FILL), 0.0);
    vec3 col = albedo * (0.40 + 0.55 * wrap + 0.12 * fill);
    vec3 hk = normalize(FEINT_KEY + v);
    float nh = max(dot(n, hk), 0.0);
    // a lacquered finish: a tight glint and a soft sheen, strongest on the black
    col += vec3(1.0) * (pow(nh, 120.0) * 1.0 + pow(nh, 16.0) * mix(0.18, 0.08, w));
    float fres = pow(1.0 - max(dot(n, v), 0.0), 3.0);
    col += vec3(0.85, 0.9, 1.0) * fres * 0.35;
    return clamp(col, 0.0, 1.0);
}

bool coinTrace(vec3 ro, vec3 rd, float footprint, out float tHit, out float nearPx, out float nearPxT, out float nearUnits) {
    tHit = 0.0;
    nearPx = 1e9;
    nearPxT = 0.0;
    nearUnits = 1e9;
    // start at the coin's bounding sphere
    float b = dot(ro, rd);
    float cc = dot(ro, ro) - pow(COIN_R + 30.0, 2.0);
    float disc = b * b - cc;
    if (disc < 0.0) {
        return false;
    }
    float sq = sqrt(disc);
    float t = max(-b - sq, 0.0);
    float t1 = -b + sq;
    nearPxT = t;
    for (int i = 0; i < 96 && t < t1; i++) {
        float d = coinMap(ro + rd * t);
        float fp = footprint * t;
        if (d < fp * 0.25) {
            tHit = t;
            nearUnits = 0.0;
            return true;
        }
        nearUnits = min(nearUnits, d);
        float px = d / fp;
        if (px < nearPx) {
            nearPx = px;
            nearPxT = t;
        }
        t += max(d * 0.95, fp * 0.2);
    }
    return false;
}

// ----------------------------------------------------------------------------------------------------------- main

void main() {
    vec2 res = Screen.xy;
    float time = Screen.z;
    vec2 pix = vec2(texCoord.x, 1.0 - texCoord.y) * res;
    vec2 centre = res * 0.5;
    float focal = res.y * 1.15;
    float mode = Look.w;
    vec2 heroC = Hero.xy;
    float heroSize = Hero.z;
    float hover = Look.z;

    // the backdrop's camera leans a little toward the pointer
    vec3 rd = normalize(vec3((pix - centre) / focal, 1.0));
    float yaw = Look.x * 0.035;
    float pitch = Look.y * 0.025;
    rd = vec3(rd.x * cos(yaw) + rd.z * sin(yaw), rd.y, -rd.x * sin(yaw) + rd.z * cos(yaw));
    rd = vec3(rd.x, rd.y * cos(pitch) - rd.z * sin(pitch), rd.y * sin(pitch) + rd.z * cos(pitch));

    // the void: near black, a faint slow haze, a little lighter low down
    vec2 uv = pix / res.y;
    float haze = fbm(uv * 2.2 + vec2(time * 0.008, -time * 0.004));
    vec3 col = vec3(0.006, 0.007, 0.010) + vec3(0.016, 0.018, 0.026) * smoothstep(0.35, 0.9, haze);
    col += vec3(0.020, 0.021, 0.026) * smoothstep(0.55, 1.0, pix.y / res.y);

    col += stars(rd, focal, time);
    col += comets(pix, centre, focal, time);

    // the crest glow behind the centrepiece, breathing slowly (as on the website)
    if (mode > -0.5) {
        float breathe = 0.5 + 0.5 * cos(time * 2.0 * PI / 4.0);
        float x = length(pix - heroC) / (heroSize * 0.95 * (1.0 - 0.06 * (1.0 - breathe)));
        float crest = x < 0.4 ? mix(0.16, 0.04, x / 0.4) : mix(0.04, 0.0, clamp((x - 0.4) / 0.28, 0.0, 1.0));
        crest = crest * mix(0.62, 1.0, breathe) * (1.0 + hover * 0.6 + Hero.w * 0.5);
        col += vec3(crest);
        // a thrown coin leaves a soft streak behind it
        float speed = length(Motion.xy);
        if (speed > 1.0) {
            vec2 back = heroC - Motion.xy * 0.14;
            float s;
            float d = segment(pix, back, heroC, s);
            float streak = clamp((speed - 140.0) / 900.0, 0.0, 1.0) * exp(-pow(d / (heroSize * 0.42), 2.0)) * (1.0 - s * 0.6);
            col += vec3(0.10) * streak * s;
        }
    }

    // the centrepiece, from its own eye
    if (mode > -0.5) {
        float fit = mode < 0.5 ? heroSize / 150.0 : heroSize / (COIN_R * 2.0);
        vec3 toPlane = vec3((pix - heroC) / fit, CAMERA);
        float planeDist = length(toPlane);
        vec3 hrd = toPlane / planeDist;
        vec3 ro = (HeroRot * vec4(0.0, 0.0, -CAMERA, 1.0)).xyz;
        vec3 ord = (HeroRot * vec4(hrd, 0.0)).xyz;
        float footprint = 1.0 / (fit * planeDist);
        float alpha = Motion.w;
        bool inReach = length(pix - heroC) < heroSize * (mode < 0.5 ? 0.82 : 0.75);
        float t = 0.0;
        float nearPx = 1e9;
        float nearPxT = 0.0;
        float nearUnits = 1e9;
        bool hit = false;
        if (inReach) {
            vec3 heroCol = vec3(1.0);
            float cover = 0.0;
            if (mode < 0.5) {
                hit = feintLogoTrace(SdfSampler, ro, ord, Shape, footprint, t, nearPx, nearPxT, nearUnits);
                if (hit || nearPx < 1.0) {
                    vec3 p = ro + ord * (hit ? t : nearPxT);
                    vec3 no = feintLogoNormal(SdfSampler, p, Shape);
                    heroCol = feintLogoShade(no, (transpose(HeroRot) * vec4(no, 0.0)).xyz, hrd);
                    cover = hit ? 1.0 : 1.0 - smoothstep(0.0, 1.0, nearPx);
                }
                float glow = feintLogoGlow(nearUnits) * (0.34 + hover * 0.14 + Hero.w * 0.08);
                col += vec3(glow) * (1.0 - cover) * alpha;
            } else {
                hit = coinTrace(ro, ord, footprint, t, nearPx, nearPxT, nearUnits);
                if (hit || nearPx < 1.0) {
                    vec3 p = ro + ord * (hit ? t : nearPxT);
                    vec3 no = coinNormal(p);
                    float e = footprint * (hit ? t : nearPxT) / (COIN_R - COIN_B * 1.6) * 0.8;
                    heroCol = coinShade(p, no, (transpose(HeroRot) * vec4(no, 0.0)).xyz, hrd, e);
                    cover = hit ? 1.0 : 1.0 - smoothstep(0.0, 1.0, nearPx);
                }
                float glow = exp(-max(nearUnits, 0.0) / 9.0) * (0.20 + hover * 0.16);
                col += vec3(glow) * (1.0 - cover) * alpha;
            }
            col = mix(col, heroCol, cover * alpha);
        }
        // the logo's rings, hidden where the logo is in front of them
        if (mode < 0.5 && length(pix - heroC) < heroSize * 1.45) {
            vec3 eye = vec3(0.0, 0.0, -CAMERA);
            vec3 rings = ring(eye, hrd, 84.6, -0.28, 0.55, 0.0, footprint, hit, t, Motion.z)
                    + ring(eye, hrd, 99.4, 0.22, -0.38, 2.1, footprint, hit, t, Motion.z);
            col += rings * (1.0 + hover * 0.5) * alpha;
        }
    }

    // a gentle vignette, then the dim behind other menus
    float vig = length((pix - centre) / res.y);
    col *= 1.0 - smoothstep(0.55, 1.25, vig) * 0.45;
    col = mix(col, vec3(0.0196, 0.0235, 0.0392), Screen.w);
    // a touch of grain so the dark gradients never band
    col += (hash12(pix + fract(time) * 91.0) - 0.5) / 255.0;
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
