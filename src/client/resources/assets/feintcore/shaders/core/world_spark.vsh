#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The title screen's world backgrounds: the square particles drifting up (camera-facing quads built each frame).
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

out vec2 sparkUv;
out vec4 sparkColor;

void main() {
    gl_Position = SceneProj * ModelViewMat * vec4(Position, 1.0);
    sparkUv = UV0;
    sparkColor = Color;
}
