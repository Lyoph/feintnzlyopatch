#version 330

#moj_import <feintcore:feint_logo.glsl>

// The "Feint logo" and "Yin yang" title backdrops, drawn whole in 3D, back to front:
//   void     deep blue space with banks of drifting nebula cloud lit along their edges, curtains of light from the
//            top, a dust of far stars, and a soft glow behind the centrepiece
//   stars    round stars on layers of depth, drifting slowly toward the viewer, so near ones pass faster (parallax)
//   comets   a few shooting stars at a time, far off, each a bright head with a tapering tail
//   hero     the centrepiece: the Feint mark (white, like the website's) inside two tilted rings of dots, or a
//            stone yin-yang coin turning slowly in the middle on charcoal
// The "Yin yang" theme normally shows two dragons over a turning stone yin-yang in smoke instead (mode 2, see
// painting()); the coin on charcoal is its fallback.
// Pixels are measured from the top left, y down. The hero has its own eye straight in front of it, so it is never seen
// skewed wherever it sits on the screen.
layout(std140) uniform SpaceConfig {
    mat4 HeroRot;  // view-space directions into the hero's own space
    vec4 Screen;   // width, height (pixels), time (s), dim (0 to 1)
    vec4 Look;     // camera lean x, y (-1 to 1), hover (0 to 1), mode (0 the logo, 1 the yin-yang coin, 2 the
                   // yin-yang dragons, -1 none)
    vec4 Hero;     // centre x, y (pixels), size (pixels: the logo's square, or the coin's diameter), glow boost
    vec4 Motion;   // hero velocity x, y (pixels/s), ring clock (s), hero alpha
    vec4 Shape;    // the logo's shape, see feint_logo.glsl
};

uniform sampler2D SdfSampler;
uniform sampler2D ArtSampler; // the yin-yang theme's dragons on transparency (mode 2)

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

// --------------------------------------------------------------------------------------------------------- nebula

// Deep blue space with banks of glowing cloud: a slowly drifting, warped density field whose undersides catch a cold
// light, bright curtains hanging from the top, and a fine dust of distant stars. q is the view direction on a plane
// one unit ahead (so it leans with the camera); res.y-relative units.
float nebulaDensity(vec2 q, float time) {
    vec2 drift = vec2(time * 0.006, -time * 0.0025);
    vec2 w = vec2(fbm(q * 1.3 + drift + 3.1), fbm(q * 1.3 - drift + 8.7));
    float n = fbm(q * 1.6 + w * 1.25 + drift * 1.5);
    // carve the banks: more cloud low down and to the sides, a clearer well round the middle
    n += 0.16 * smoothstep(-0.1, 0.55, q.y) + 0.08 * smoothstep(0.3, 0.9, abs(q.x));
    return n;
}

vec3 nebula(vec2 q, vec2 pix, vec2 res, float time) {
    vec3 col = mix(vec3(0.003, 0.008, 0.026), vec3(0.008, 0.024, 0.070), smoothstep(0.9, -0.6, q.y));
    float n = nebulaDensity(q, time);
    // light from above: where the density falls away below a point, its edge is lit
    float below = nebulaDensity(q + vec2(0.0, 0.018), time);
    float wisps = fbm(q * 9.0 + vec2(n * 3.0, time * 0.01));
    float fine = smoothstep(0.30, 0.80, wisps);
    // a ragged edge: the threshold wanders with fine detail, so the banks end in torn, glowing lips
    float edgeN = n + (fine - 0.5) * 0.07;
    float body = smoothstep(0.545, 0.585, edgeN);
    float lip = exp(-abs(edgeN - 0.565) * 55.0);
    float light = clamp((n - below) * 10.0 + 0.25, 0.0, 1.0);
    vec3 deep = vec3(0.016, 0.060, 0.20);
    vec3 lit = vec3(0.30, 0.62, 1.0);
    // inside a bank: deep blue, lighter toward its lit edge and in its wisps
    float inner = smoothstep(0.75, 0.56, n);
    col += deep * body * (0.55 + 0.55 * fine) + vec3(0.04, 0.13, 0.38) * body * inner * light * (0.5 + 0.7 * fine);
    // the lip of each bank glows, brightest where it is lit from above
    col += lit * lip * (0.25 + 0.95 * light) * (0.55 + 0.6 * fine);
    // a soft halo spilling out past the edge
    col += vec3(0.03, 0.09, 0.26) * exp(-max(0.565 - edgeN, 0.0) * 18.0) * (1.0 - body) * (0.4 + 0.6 * light);
    // curtains of light hanging from the top
    float curtain = fbm(vec2(q.x * 5.0 + time * 0.004, q.y * 0.5 - time * 0.01));
    float topBand = smoothstep(0.15, -0.65, q.y);
    col += vec3(0.08, 0.26, 0.75) * pow(smoothstep(0.45, 0.85, curtain), 2.0) * topBand * exp(-q.x * q.x * 2.2) * 0.9;
    // fine dust of distant stars, brighter in the clear parts
    vec2 cell = floor(pix / 3.0);
    vec4 h = hash43(vec3(cell, 7.0));
    if (h.w < 0.035) {
        float d = length(pix - (cell + 0.5 + (h.xy - 0.5) * 1.6) * 3.0);
        float b = mix(0.25, 0.9, h.z * h.z) * (0.75 + 0.25 * sin(time * (0.6 + h.x * 2.0) + h.y * 30.0));
        col += vec3(0.75, 0.85, 1.0) * b * exp(-d * d * 1.6) * (1.0 - 0.5 * body);
    }
    return col;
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

// The coin's face: a yin-yang carved in rough stone, in a plain raised rim. Face units: the face is a disc of radius
// 1, y down.

const float YY_R = 0.86;     // the yin-yang's radius
const float BAND_IN = 0.895; // the rim
const float BAND_OUT = 0.965;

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

// the face's relief height; zone is 0 on the yin-yang, 1 on the rim
float coinFace(vec2 u, float e, out float zone) {
    float r = length(u);
    // a raised yin-yang, a sunken groove round it, then the rim
    float groove = smoothstep(YY_R - e, YY_R + 0.012 + e, r) * (1.0 - smoothstep(BAND_IN - 0.012 - e, BAND_IN + e, r));
    float inBand = smoothstep(BAND_IN - e, BAND_IN + e, r);
    float gold = mix(0.55, 0.9, smoothstep(BAND_OUT - e, BAND_OUT + 0.01 + e, r));
    // the yin-yang domes very slightly, so its gloss moves as it turns
    float dome = 0.5 - 0.15 * pow(r / YY_R, 2.0);
    zone = max(groove, inBand);
    return mix(mix(dome, -0.25, groove), gold, inBand);
}

vec3 coinShade(vec3 p, vec3 no, vec3 n, vec3 rdView, float e) {
    vec3 v = -rdView;
    const float FACE = COIN_R - COIN_B * 1.6;
    vec2 u = p.xy / FACE;
    float mirror = 1.0;
    if (p.z > 0.0) {
        u.x = -u.x; // the back shows the same face, mirrored
        mirror = -1.0;
    }
    float onFace = smoothstep(0.85, 0.97, abs(no.z)) * (1.0 - smoothstep(0.985, 1.0, length(u)));
    float zone;
    float h = coinFace(u, e, zone);
    // the relief bends the face's normal: sample the height either side
    float s = max(e, 0.0015);
    float z2;
    float hx = (coinFace(u + vec2(s, 0.0), e, z2) - h) / s;
    float hy = (coinFace(u + vec2(0.0, s), e, z2) - h) / s;
    vec3 bumped = normalize(no + vec3(-hx * mirror, -hy, 0.0) * (1.1 / FACE) * onFace);
    n = (transpose(HeroRot) * vec4(bumped, 0.0)).xyz;

    float wrap = 0.5 + 0.5 * dot(n, FEINT_KEY);
    float fill = max(dot(n, FEINT_FILL), 0.0);
    vec3 hk = normalize(FEINT_KEY + v);
    float nh = max(dot(n, hk), 0.0);
    float fres = pow(1.0 - max(dot(n, v), 0.0), 3.0);
    vec3 refl = reflect(-v, n);
    float sky = smoothstep(-0.3, 0.8, -refl.y); // y is down: light from above

    // rough stone: mottled, speckled, matte, with only a faint sheen
    float w = yinYang(u / YY_R, e / YY_R);
    float mottle = fbm(u * 5.0 + 3.0);
    float speck = noise(u * 90.0);
    float stone = 0.78 + 0.32 * mottle + 0.14 * (speck - 0.5);
    vec3 alb = mix(vec3(0.075, 0.077, 0.085), vec3(0.50, 0.505, 0.53), w) * stone;
    vec3 col = alb * (0.42 + 0.62 * wrap + 0.10 * fill);
    col += vec3(1.0) * (pow(nh, 24.0) * 0.06 + sky * 0.025);
    col += vec3(0.85, 0.9, 1.0) * fres * 0.12;

    // the rim and the coin's edge: darker stone
    float rimness = max(zone, 1.0 - onFace);
    vec3 rimAlb = vec3(0.16, 0.165, 0.18) * stone * (0.6 + 0.5 * smoothstep(0.1, 0.6, h));
    vec3 rimCol = rimAlb * (0.35 + 0.7 * wrap) + vec3(1.0) * (pow(nh, 24.0) * 0.05 + fres * 0.08);
    col = mix(col, rimCol, rimness);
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

// ------------------------------------------------------------------------------------------------ the charcoal

// Behind the yin-yang: a dark, mottled charcoal surface with a fine grain, lighter behind the coin, a faint mist
// drifting across it, and brushed ink rings round the coin.
vec3 charcoal(vec2 pix, vec2 res, vec2 heroC, float heroSize, float time) {
    vec2 uv = pix / res.y;
    float mottle = fbm(uv * 3.2 + 1.7);
    float fine = fbm(uv * 16.0 + 4.3);
    float grain = hash12(floor(pix));
    float v = 0.040 + 0.040 * mottle + 0.022 * (fine - 0.5) + (grain - 0.5) * 0.014;
    // pale flecks, like a rough surface catching light
    v += 0.05 * smoothstep(0.985, 1.0, hash12(floor(pix * 0.5) + 17.0)) * fine;
    v += 0.018 * smoothstep(0.45, 0.85, fbm(uv * 1.4 + vec2(time * 0.012, -time * 0.004)));
    float dC = length(pix - heroC) / heroSize;
    v *= 1.0 + 0.55 * exp(-dC * dC * 0.8);
    vec3 col = vec3(v) * vec3(0.97, 0.985, 1.02);
    // brushed rings round the coin, broken and dry like a brush stroke, turning with it
    vec2 q = (pix - heroC) / (heroSize * 0.5);
    float r = length(q);
    float th = atan(q.y, q.x) + time * 0.25;
    float rings = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float rad = 1.07 + 0.075 * fi;
        float width = 0.022 + 0.012 * sin(th * 2.0 + fi * 2.0);
        float dry = smoothstep(0.35, 0.7, fbm(vec2(th * 6.0 + fi * 11.0, r * 40.0)));
        float span = smoothstep(-0.2, 0.3, sin(th + fi * 2.4)) ;
        rings = max(rings, (1.0 - smoothstep(width * 0.6, width, abs(r - rad))) * dry * span);
    }
    col = mix(col, vec3(0.20, 0.205, 0.22), rings * 0.8);
    return col;
}

// ------------------------------------------------------------------------------------------------- the painting

// The yin-yang theme, in three layers. At the back, drifting smoke like the launcher's. In the middle, a stone yin-yang
// with two broken rings round it, turning slowly. On top, two painted dragons (textures/title/dragons.png, 736 x 1308,
// on transparency) fitted to the screen's height, casting a soft shadow on the stone. Only the dragons' heads move: each
// is turned a little round its neck, fading to nothing a short way out, so the bodies stay exactly as painted.
const vec2 ART = vec2(736.0, 1308.0);
const vec2 YY_C = vec2(370.0, 660.0); // the yin-yang's centre and radius on the dragons' canvas
const float YY_SIZE = 200.0;

vec2 swayHead(vec2 a, vec2 head, vec2 neck, float reach, float angle) {
    float w = 1.0 - smoothstep(reach * 0.45, reach, length(a - head));
    float k = -angle * w;
    vec2 d = a - neck;
    return neck + vec2(d.x * cos(k) - d.y * sin(k), d.x * sin(k) + d.y * cos(k));
}

// the launcher's smoke (feint-client-launcher, startSmoke): where smoke gathers, then warped ridged filaments in it
float smokeFbm(vec2 p) {
    return noise(p) * 0.5 + noise(p * 2.03) * 0.27 + noise(p * 4.1) * 0.15 + noise(p * 8.3) * 0.08;
}

float smokeFbm2(vec2 p) {
    return noise(p) * 0.65 + noise(p * 2.1) * 0.35;
}

float smoke(vec2 pix, vec2 res, float time) {
    vec2 f = pix / res;
    vec2 n = vec2(f.x * res.x / res.y, f.y) * 2.4;
    float cover = smokeFbm2(n * 0.45 + vec2(time * 0.03, -time * 0.02));
    float warp = smokeFbm2(n * 0.9 + vec2(time * 0.05, -time * 0.035));
    float v = smokeFbm(n * 1.25 + vec2(warp * 2.4 - time * 0.07, warp * 1.7 + time * 0.04));
    float ridge = 1.0 - abs(v * 2.0 - 1.0);
    float body = max(0.0, cover - 0.36);
    float wisp = min(1.0, pow(ridge, 5.0) * body * 3.6);
    float haze = min(1.0, body * 1.4);
    return min(110.0, wisp * 85.0 + haze * 9.0) / 255.0;
}

// 1 light, 0 dark, on a disc of radius 1 (y down): light on the right with its dark eye at the top
float yinYangLayer(vec2 u, float e) {
    float top = length(u - vec2(0.0, -0.5));
    float bottom = length(u - vec2(0.0, 0.5));
    float c = smoothstep(-e, e, u.x);
    c = mix(c, 1.0, 1.0 - smoothstep(0.5 - e, 0.5 + e, top));
    c = mix(c, 0.0, 1.0 - smoothstep(0.5 - e, 0.5 + e, bottom));
    c = mix(c, 0.0, 1.0 - smoothstep(0.2 - e, 0.2 + e, top));
    c = mix(c, 1.0, 1.0 - smoothstep(0.2 - e, 0.2 + e, bottom));
    return c;
}

// the stone yin-yang and its rings over the backdrop, turned by spin; a is on the dragons' canvas, px one screen pixel
vec3 stoneYinYang(vec3 col, vec2 a, float spin, float px) {
    vec2 d = (a - YY_C) / YY_SIZE;
    float cs = cos(spin), sn = sin(spin);
    vec2 u = vec2(d.x * cs + d.y * sn, -d.x * sn + d.y * cs);
    float r = length(u);
    float e = px / YY_SIZE * 1.2;
    // the stone's grain turns with it
    vec2 g = u * YY_SIZE;
    float grain = 0.82 + 0.30 * fbm(g * 0.045 + 5.0) + 0.22 * (hash12(floor(g * 1.3)) - 0.5) + 0.10 * (fbm(g * 0.6) - 0.5);
    float wear = smoothstep(0.35, 0.75, fbm(g * 0.012 + 11.0));
    vec3 light = vec3(0.50, 0.50, 0.565) * grain * (0.92 + 0.12 * wear);
    vec3 dark = vec3(0.090, 0.088, 0.108) * (0.85 + 0.35 * (grain - 0.82));
    float disc = 1.0 - smoothstep(1.0 - e, 1.0 + e, r);
    vec3 face = mix(dark, light, yinYangLayer(u, e));
    // a little shading toward the rim, as if lit from the upper left
    face *= 0.93 + 0.10 * dot(normalize(u + 1e-4), normalize(vec2(-0.5, -0.8))) * smoothstep(0.75, 1.0, r);
    col = mix(col, face, disc);
    // two rings, each laid down in broken brush strokes that turn with the stone
    float th = atan(u.y, u.x);
    for (int i = 0; i < 2; i++) {
        float fi = float(i);
        float rad = 1.105 + 0.12 * fi;
        float width = (0.042 - 0.012 * fi) * (0.8 + 0.4 * noise(vec2(th * 3.0 + fi * 7.0, 1.0)));
        float band = 1.0 - smoothstep(width - e, width + e, abs(r - rad));
        float stroke = smoothstep(0.30, 0.55, fbm(vec2(th * 1.6 + fi * 13.0, fi)) + 0.15 * sin(th * 2.0 + fi * 2.4));
        float dry = 0.75 + 0.25 * smoothstep(0.3, 0.7, fbm(vec2(th * 30.0 + fi * 11.0, r * 60.0)));
        vec3 ringCol = vec3(0.40, 0.40, 0.45) * grain * dry;
        col = mix(col, ringCol, band * stroke * 0.92);
    }
    return col;
}

vec3 painting(vec2 pix, vec2 res, vec2 heroC, float heroSize, float time) {
    float scale = res.y / ART.y;
    vec2 a0 = (pix - vec2(heroC.x, res.y * 0.5)) / scale + ART * 0.5;
    float px = 1.0 / scale;

    // the back: near black, and the launcher's smoke, calmer toward the middle
    float calm = min(1.0, abs(pix.x / res.x - 0.5) * 2.0 + 0.3);
    vec3 col = vec3(4.0 / 255.0) + vec3(smoke(pix, res, time) * calm);
    col += vec3(0.010, 0.010, 0.013) * (1.0 - smoothstep(0.0, 1.0, length((a0 - YY_C) / (YY_SIZE * 2.6))));

    // the middle: the yin-yang, turning slowly
    col = stoneYinYang(col, a0, time * 0.12, px);

    // the top: the dragons, their heads swaying, with a soft shadow on what lies under them
    vec2 a = swayHead(a0, vec2(250.0, 195.0), vec2(205.0, 300.0), 130.0, 0.035 * sin(time * 0.50) + 0.015 * sin(time * 0.23));
    a = swayHead(a, vec2(480.0, 1110.0), vec2(525.0, 1005.0), 130.0, 0.035 * sin(time * 0.43 + 2.0) + 0.015 * sin(time * 0.19));
    float shade = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        vec2 o = vec2(9.0, 14.0) + 7.0 * vec2(cos(fi * 1.047), sin(fi * 1.047));
        shade += texture(ArtSampler, clamp((a - o) / ART, 0.0, 1.0)).a;
    }
    col *= 1.0 - 0.45 * shade / 6.0;
    vec4 dragons = texture(ArtSampler, clamp(a / ART, vec2(0.5) / ART, 1.0 - vec2(0.5) / ART));
    if (any(lessThan(a, vec2(0.0))) || any(greaterThan(a, ART))) {
        dragons = vec4(0.0);
    }
    col = mix(col, dragons.rgb, dragons.a);

    // the launcher's vignette, off-centre a little
    vec2 v = (pix / res - vec2(0.55, 0.45)) / vec2(0.7, 0.6);
    col *= 1.0 - 0.45 * smoothstep(0.35, 1.1, length(v));
    return col;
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

    if (mode > 1.5) {
        col = painting(pix, res, heroC, heroSize, time);
    } else if (mode > 0.5) {
        // the yin-yang coin's own backdrop: charcoal instead of stars
        col = charcoal(pix, res, heroC, heroSize, time);
    } else {
        col = nebula(rd.xy / rd.z * 1.15 * vec2(1.0), pix, res, time);
        col += stars(rd, focal, time) * vec3(0.85, 0.93, 1.05);
        col += comets(pix, centre, focal, time);
    }

    // the crest glow behind the centrepiece, breathing slowly (as on the website)
    if (mode > -0.5 && mode < 1.5) {
        float breathe = 0.5 + 0.5 * cos(time * 2.0 * PI / 4.0);
        float x = length(pix - heroC) / (heroSize * 0.95 * (1.0 - 0.06 * (1.0 - breathe)));
        float crest = x < 0.4 ? mix(0.16, 0.04, x / 0.4) : mix(0.04, 0.0, clamp((x - 0.4) / 0.28, 0.0, 1.0));
        crest = crest * mix(0.62, 1.0, breathe) * (1.0 + hover * 0.6 + Hero.w * 0.5);
        col += (mode > 0.5 ? vec3(crest) * 0.25 : vec3(crest) * vec3(0.70, 0.86, 1.15));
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
    if (mode > -0.5 && mode < 1.5) {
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

    if (mode > 1.5) {
        // the grain of a print
        col *= 0.95 + 0.10 * hash12(floor(pix) + 3.0);
    }

    // a gentle vignette, then the dim behind other menus
    float vig = length((pix - centre) / res.y);
    col *= 1.0 - smoothstep(0.55, 1.25, vig) * 0.45;
    col = mix(col, vec3(0.0196, 0.0235, 0.0392), Screen.w);
    // a touch of grain so the dark gradients never band
    col += (hash12(pix + fract(time) * 91.0) - 0.5) / 255.0;
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
