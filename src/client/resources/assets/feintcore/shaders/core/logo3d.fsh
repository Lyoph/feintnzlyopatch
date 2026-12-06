#version 330

#moj_import <feintcore:feint_logo.glsl>

// A logo icon: the Feint mark as a solid white slab (see feint_logo.glsl), turning, on a see-through square, with its
// soft glow. The eye sits at (0, 0, -View.z) looking down +z; the image plane is z = 0.
layout(std140) uniform LogoConfig {
    mat4 Rot;    // turns view-space directions into the logo's own space (its transpose turns them back)
    vec4 View;   // size in pixels, pixels per logo unit, camera distance, alpha
    vec4 Shape;  // see feint_logo.glsl
};

uniform sampler2D SdfSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    float size = View.x;
    float fit = View.y;
    vec2 pix = vec2(texCoord.x, 1.0 - texCoord.y) * size;
    vec3 toPlane = vec3((pix - size * 0.5) / fit, View.z);
    float planeDist = length(toPlane);
    vec3 rdView = toPlane / planeDist;
    vec3 ro = (Rot * vec4(0.0, 0.0, -View.z, 1.0)).xyz;
    vec3 rd = (Rot * vec4(rdView, 0.0)).xyz;

    float t;
    float nearPx;
    float nearPxT;
    float nearUnits;
    bool hit = feintLogoTrace(SdfSampler, ro, rd, Shape, 1.0 / (fit * planeDist), t, nearPx, nearPxT, nearUnits);
    vec3 col = vec3(1.0);
    float cover = 0.0;
    if (hit) {
        vec3 p = ro + rd * t;
        vec3 no = feintLogoNormal(SdfSampler, p, Shape);
        col = feintLogoShade(no, (transpose(Rot) * vec4(no, 0.0)).xyz, rdView);
        cover = 1.0;
    } else if (nearPx < 1.0) {
        vec3 p = ro + rd * nearPxT;
        vec3 no = feintLogoNormal(SdfSampler, p, Shape);
        col = feintLogoShade(no, (transpose(Rot) * vec4(no, 0.0)).xyz, rdView);
        cover = 1.0 - smoothstep(0.0, 1.0, nearPx);
    }
    // the glow, white, under the mark
    float glow = feintLogoGlow(nearUnits) * 0.30;
    float a = cover + glow * (1.0 - cover);
    if (a <= 0.002) {
        fragColor = vec4(0.0);
        return;
    }
    col = (col * cover + vec3(1.0) * glow * (1.0 - cover)) / a;
    fragColor = vec4(col, a * View.w);
}
