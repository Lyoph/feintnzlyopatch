#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The title screen's world backgrounds (WorldScene.java): blocks, floating blocks, end crystals and the dragon.
// TextureMat carries the model matrix, ModelOffset slides a column of land, and ColorModulator.x picks the fog:
// 0 for the rolling land (fading in at its far edge), 1 for everything else (starting ColorModulator.y out).
layout(std140) uniform WorldConfig {
    mat4 SceneProj;
    vec4 Info;
    vec4 Land;
    vec4 Screen;
    vec4 Moon;
    vec4 Lights[11];
};

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec2 faceUv;
out vec4 faceInfo;
out vec3 worldPos;
out float fogAmount;

void main() {
    vec4 w = TextureMat * vec4(Position + ModelOffset, 1.0);
    worldPos = w.xyz;
    vec4 v = ModelViewMat * w;
    gl_Position = SceneProj * v;
    float dist = length(v.xyz);
    if (ColorModulator.x < 0.5) {
        fogAmount = exp(-dist * 0.055) * smoothstep(0.0, 6.0, w.z + Land.x - 2.0);
    } else {
        fogAmount = exp(-max(dist - ColorModulator.y, 0.0) * 0.05) * 1.25;
    }
    faceUv = UV0;
    faceInfo = Color;
}
