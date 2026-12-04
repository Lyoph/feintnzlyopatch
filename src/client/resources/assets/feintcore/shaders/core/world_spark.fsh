#version 330

layout(std140) uniform WorldConfig {
    mat4 SceneProj;
    vec4 Info;
    vec4 Land;
    vec4 Screen;
    vec4 Moon;
    vec4 Lights[11];
};

in vec2 sparkUv;
in vec4 sparkColor;

out vec4 fragColor;

void main() {
    // square, like Minecraft's particles, with a brighter middle block; added onto the scene
    vec2 c = abs(sparkUv - 0.5);
    float core = step(max(c.x, c.y), 0.25);
    vec3 tint = vec3(1.0);
    if (Info.x > 1.5) tint = mix(vec3(0.62, 0.3, 0.95), vec3(0.95, 0.72, 1.0), core);
    else if (Info.x > 0.5) tint = mix(vec3(1.0, 0.36, 0.1), vec3(1.0, 0.8, 0.38), core) * 1.3;
    fragColor = vec4(tint * sparkColor.a * (0.55 + core * 0.45) * (1.0 - Info.w), 1.0);
}
