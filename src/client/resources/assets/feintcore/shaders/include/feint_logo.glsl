#version 330

// The Feint mark as a solid: its outline (a 2D signed distance field, 16 bits split over a texel's red and green) is
// extruded to a thin slab and its edges rounded off, then ray-marched. Shared by the logo icons (core/logo3d) and the
// title backdrop (core/space_scene).
//
// Logo units: the mark spans 128, centred on 0, y down the screen, z away from the viewer.
// shape: x half the thickness, y bevel radius, z the field's band (its largest stored distance), w field texels.

const vec3 FEINT_KEY = vec3(-0.4355, -0.7259, -0.5323); // towards the key light: top left, in front
const vec3 FEINT_FILL = vec3(0.7011, 0.3505, -0.6210);  // a dim fill from the lower right

float feintLogoDecode(vec4 t, float band) {
    return ((t.r * 255.0 * 256.0 + t.g * 255.0) / 65535.0 * 2.0 - 1.0) * band;
}

// The outline's signed distance (outside positive), bilinear between texel centres; the field is read with nearest
// sampling, since its two bytes cannot be filtered separately.
float feintLogoField(sampler2D sdf, vec2 q, vec4 shape) {
    float n = shape.w;
    vec2 tc = (q + 64.0) / 128.0 * n - 0.5;
    vec2 i = floor(tc);
    vec2 f = tc - i;
    vec2 c = (i + 0.5) / n;
    float px = 1.0 / n;
    float a = feintLogoDecode(texture(sdf, c), shape.z);
    float b = feintLogoDecode(texture(sdf, c + vec2(px, 0.0)), shape.z);
    float d = feintLogoDecode(texture(sdf, c + vec2(0.0, px)), shape.z);
    float e = feintLogoDecode(texture(sdf, c + vec2(px, px)), shape.z);
    float v = mix(mix(a, b, f.x), mix(d, e, f.x), f.y);
    // past the field's square it only gets further away
    return max(v, length(max(abs(q) - 63.0, 0.0)));
}

// The extruded slab with rounded edges.
float feintLogoMap(sampler2D sdf, vec3 p, vec4 shape) {
    float r = shape.y;
    vec2 w = vec2(feintLogoField(sdf, p.xy, shape) + r * 0.5, abs(p.z) - (shape.x - r));
    return min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - r;
}

// The surface normal from the slab's profile. The outline's direction is its gradient taken over most of a unit, which
// averages out the traced outline's small wobbles so the sides shade smoothly; the faces stay exactly flat.
vec3 feintLogoNormal(sampler2D sdf, vec3 p, vec4 shape) {
    const float h = 0.7;
    vec2 g = vec2(feintLogoField(sdf, p.xy + vec2(h, 0.0), shape) - feintLogoField(sdf, p.xy - vec2(h, 0.0), shape),
            feintLogoField(sdf, p.xy + vec2(0.0, h), shape) - feintLogoField(sdf, p.xy - vec2(0.0, h), shape));
    g = length(g) > 1e-6 ? normalize(g) : vec2(0.0);
    float r = shape.y;
    vec2 w = vec2(feintLogoField(sdf, p.xy, shape) + r * 0.5, abs(p.z) - (shape.x - r));
    vec2 k;
    if (w.x > 0.0 || w.y > 0.0) {
        vec2 o = max(w, 0.0);
        k = length(o) > 1e-6 ? normalize(o) : vec2(0.0, 1.0);
    } else {
        k = w.x > w.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0);
    }
    return normalize(vec3(g * k.x, k.y * sign(p.z)));
}

// Marches a ray (in logo space) through the slab. footprint is one pixel's width per unit along the ray. Gives where it
// hit, and how near it came before that: in pixels (for anti-aliasing the silhouette) and in logo units (for the glow).
bool feintLogoTrace(sampler2D sdf, vec3 ro, vec3 rd, vec4 shape, float footprint, out float tHit, out float nearPx,
        out float nearPxT, out float nearUnits) {
    tHit = 0.0;
    nearPx = 1e9;
    nearPxT = 0.0;
    nearUnits = 1e9;
    // march well beyond the slab's faces too, so the glow (which fades over a few units) is measured all round it and
    // never ends on the straight line where a ray first meets the slab
    float slab = shape.x + 14.0;
    float t0;
    float t1;
    if (abs(rd.z) < 1e-5) {
        if (abs(ro.z) > slab) {
            return false;
        }
        t0 = 0.0;
        t1 = 1e5;
    } else {
        float ta = (-slab - ro.z) / rd.z;
        float tb = (slab - ro.z) / rd.z;
        t0 = max(min(ta, tb), 0.0);
        t1 = max(ta, tb);
    }
    float t = t0;
    nearPxT = t0;
    for (int i = 0; i < 128 && t < t1; i++) {
        float d = feintLogoMap(sdf, ro + rd * t, shape);
        float fp = footprint * t;
        if (d < fp * 0.25) {
            for (int j = 0; j < 3; j++) {
                t += feintLogoMap(sdf, ro + rd * t, shape);
            }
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
        t += max(d * 0.9, fp * 0.2);
    }
    return false;
}

// The website's mark, made solid: bright white faces with a faint pearly sheen, soft grey sides, and crisp glints along
// the rounded edges. no is the normal in logo space, n in view space, rd the view ray.
vec3 feintLogoShade(vec3 no, vec3 n, vec3 rd) {
    vec3 v = -rd;
    float face = smoothstep(0.55, 0.95, abs(no.z));
    float wrap = 0.5 + 0.5 * dot(n, FEINT_KEY);
    float fill = max(dot(n, FEINT_FILL), 0.0);
    vec3 base = mix(vec3(0.50, 0.52, 0.58), vec3(0.95, 0.955, 0.97), face);
    vec3 col = base * (0.42 + 0.48 * wrap + 0.14 * fill) + vec3(0.16) * face;
    vec3 hk = normalize(FEINT_KEY + v);
    float nh = max(dot(n, hk), 0.0);
    col += vec3(1.0, 0.99, 0.97) * (pow(nh, 80.0) * 1.1 + pow(nh, 12.0) * 0.12);
    float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0);
    col += vec3(0.85, 0.9, 1.0) * rim * 0.30;
    return clamp(col, 0.0, 1.0);
}

// The white glow round the mark, like the website's drop shadow, from how near a ray passed it (logo units).
float feintLogoGlow(float nearUnits) {
    return exp(-max(nearUnits, 0.0) / 3.2);
}
